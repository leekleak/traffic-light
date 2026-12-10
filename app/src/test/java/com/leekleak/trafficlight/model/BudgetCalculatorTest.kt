package com.leekleak.trafficlight.model

import com.leekleak.core.util.DataSize
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanExtra
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.database.TimeInterval
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.TimeZone

class BudgetCalculatorTest {
    private lateinit var originalZone: TimeZone

    // 20 days left in a June 1 - July 1 period
    private val now = LocalDateTime.of(2023, 6, 11, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() {
        originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    private fun plan(
        size: Long = 30_000L,
        start: LocalDateTime = LocalDate.of(2023, 6, 1).atStartOfDay(),
        interval: TimeInterval = TimeInterval.MONTH,
    ) = DataPlan(
        hashedSubscriberID = "hash",
        encryptedSubscriberID = "enc",
        startDate = start.toTimestamp(),
        interval = interval,
        mainDataSize = DataSize(size),
    )

    private fun extra(
        amount: Long,
        used: Long,
        start: LocalDateTime,
        expiry: LocalDateTime,
    ) = DataPlanExtra(
        dataAmount = DataSize(amount),
        dataUsed = used,
        startStamp = start.toTimestamp(),
        expiryStamp = expiry.toTimestamp(),
    )

    private fun compute(
        plan: DataPlan = plan(),
        mainUsed: Long,
        extras: List<DataPlanExtra> = emptyList(),
        usedByDate: Map<LocalDate, Long> = emptyMap(),
        at: LocalDateTime = now,
    ) = BudgetCalculator.compute(plan, DataPlanSnapshot(mainDataUsed = mainUsed, extras = extras), usedByDate, at)

    @Test
    fun `today is the midnight remainder spread over the days left`() {
        val budget = compute(mainUsed = 10_500L, usedByDate = mapOf(today to 500L))

        assertEquals(DayBudget(today, allowance = 1_000L, used = 500L), budget.today)
        assertEquals(500L, budget.today.remaining)
    }

    @Test
    fun `last day keeps the whole midnight remainder as allowance`() {
        val lastDay = LocalDateTime.of(2023, 6, 30, 12, 0)
        val budget = compute(
            mainUsed = 29_000L,
            usedByDate = mapOf(lastDay.toLocalDate() to 1_000L),
            at = lastDay,
        )

        assertEquals(2_000L, budget.today.allowance)
        assertEquals(1_000L, budget.today.remaining)
        assertFalse(budget.today.isOvershot)
    }

    @Test
    fun `overshoot starts once the allowance is fully used`() {
        assertFalse(compute(mainUsed = 10_999L, usedByDate = mapOf(today to 999L)).today.isOvershot)
        assertTrue(compute(mainUsed = 11_000L, usedByDate = mapOf(today to 1_000L)).today.isOvershot)
    }

    @Test
    fun `exhausted plan has no allowance and is not overshot`() {
        val budget = compute(mainUsed = 31_000L, usedByDate = mapOf(today to 200L))

        assertEquals(0L, budget.today.allowance)
        assertEquals(0L, budget.today.remaining)
        assertFalse(budget.today.isOvershot)
    }

    @Test
    fun `usage beyond what the plan recorded is not charged`() {
        val budget = compute(mainUsed = 100L, usedByDate = mapOf(today to 1_100L))

        assertEquals(DayBudget(today, allowance = 1_500L, used = 100L), budget.today)
    }

    @Test
    fun `extra expiring with the period pools with the main plan`() {
        val rollover = extra(
            amount = 2_000L,
            used = 0L,
            start = LocalDate.of(2023, 6, 1).atStartOfDay(),
            expiry = LocalDate.of(2023, 7, 1).atStartOfDay(),
        )
        val budget = compute(mainUsed = 10_000L, extras = listOf(rollover))

        assertEquals(1_100L, budget.today.allowance)
    }

    @Test
    fun `extra expiring soon is spread over its own days`() {
        val topUp = extra(
            amount = 5_000L,
            used = 0L,
            start = LocalDate.of(2023, 6, 10).atStartOfDay(),
            expiry = LocalDate.of(2023, 6, 13).atStartOfDay(),
        )
        val budget = compute(mainUsed = 10_000L, extras = listOf(topUp))

        assertEquals(1_000L + 2_500L, budget.today.allowance)
    }

    @Test
    fun `extra outliving the period is spread over its own days`() {
        val longLived = extra(
            amount = 9_000L,
            used = 0L,
            start = LocalDate.of(2023, 6, 1).atStartOfDay(),
            expiry = LocalDate.of(2023, 9, 9).atStartOfDay(),
        )
        val budget = compute(mainUsed = 10_000L, extras = listOf(longLived))

        assertEquals(1_000L + 100L, budget.today.allowance)
    }

    @Test
    fun `extra starting in the future is ignored`() {
        val future = extra(
            amount = 5_000L,
            used = 0L,
            start = LocalDate.of(2023, 6, 12).atStartOfDay(),
            expiry = LocalDate.of(2023, 6, 20).atStartOfDay(),
        )
        val budget = compute(mainUsed = 10_000L, extras = listOf(future))

        assertEquals(1_000L, budget.today.allowance)
    }

    @Test
    fun `usage absorbed by an extra leaves the main allowance alone`() {
        val topUp = extra(
            amount = 5_000L,
            used = 800L,
            start = LocalDate.of(2023, 6, 10).atStartOfDay(),
            expiry = LocalDate.of(2023, 6, 21).atStartOfDay(),
        )
        val budget = compute(
            mainUsed = 10_000L,
            extras = listOf(topUp),
            usedByDate = mapOf(today to 500L),
        )

        assertEquals(DayBudget(today, allowance = 1_000L + 470L, used = 500L), budget.today)
    }

    @Test
    fun `usage spilling from an exhausted extra into the main plan is split between them`() {
        val rollover = extra(
            amount = 1_000L,
            used = 1_000L,
            start = LocalDate.of(2023, 6, 1).atStartOfDay(),
            expiry = LocalDate.of(2023, 7, 1).atStartOfDay(),
        )
        val budget = compute(
            mainUsed = 200L,
            extras = listOf(rollover),
            usedByDate = mapOf(today to 700L),
        )

        // Start of day: main untouched, 500 left in the extra
        assertEquals(DayBudget(today, allowance = 1_500L + 25L, used = 700L), budget.today)
    }

    @Test
    fun `extra that expired earlier today still counts for today`() {
        val expired = extra(
            amount = 1_000L,
            used = 400L,
            start = LocalDate.of(2023, 6, 5).atStartOfDay(),
            expiry = LocalDateTime.of(2023, 6, 11, 6, 0),
        ).copy(expired = true)
        val budget = compute(mainUsed = 10_000L, extras = listOf(expired))

        assertEquals(1_000L + 600L, budget.today.allowance)
    }

    @Test
    fun `unlimited extra absorbs usage without being charged`() {
        val unlimited = extra(
            amount = 0L,
            used = 500L,
            start = LocalDate.of(2023, 6, 10).atStartOfDay(),
            expiry = LocalDate.of(2023, 6, 21).atStartOfDay(),
        )
        val budget = compute(
            mainUsed = 10_000L,
            extras = listOf(unlimited),
            usedByDate = mapOf(today to 500L),
        )

        assertEquals(DayBudget(today, allowance = 1_000L, used = 0L), budget.today)
    }

    @Test
    fun `past days are rebuilt by rewinding usage`() {
        val budget = compute(
            mainUsed = 9_500L,
            usedByDate = mapOf(
                today to 200L,
                today.minusDays(1) to 300L,
                today.minusDays(2) to 1_000L,
            ),
        )

        assertEquals(
            listOf(
                DayBudget(today.minusDays(2), allowance = 1_000L, used = 1_000L),
                DayBudget(today.minusDays(1), allowance = 1_000L, used = 300L),
                DayBudget(today, allowance = 1_035L, used = 200L),
            ),
            budget.days,
        )
        assertTrue(budget.days.first().isOvershot)
    }

    @Test
    fun `extra that expired yesterday counts for yesterday only`() {
        val expired = extra(
            amount = 1_000L,
            used = 400L,
            start = LocalDate.of(2023, 6, 5).atStartOfDay(),
            expiry = LocalDateTime.of(2023, 6, 10, 18, 0),
        ).copy(expired = true)
        val budget = compute(
            mainUsed = 9_500L,
            extras = listOf(expired),
            usedByDate = mapOf(today to 200L, today.minusDays(1) to 300L),
        )

        assertEquals(
            listOf(
                DayBudget(today.minusDays(1), allowance = 1_000L + 600L, used = 300L),
                DayBudget(today, allowance = 1_035L, used = 200L),
            ),
            budget.days,
        )
    }

    @Test
    fun `days stop at the first date without usage`() {
        val budget = compute(
            mainUsed = 9_500L,
            usedByDate = mapOf(today to 200L, today.minusDays(2) to 1_000L),
        )

        assertEquals(listOf(today), budget.days.map { it.date })
    }

    @Test
    fun `days before the current period are left out`() {
        val secondDay = LocalDateTime.of(2023, 6, 2, 12, 0)
        val date = secondDay.toLocalDate()

        val windows = BudgetCalculator.dayWindows(plan(), secondDay, lookbackDays = 5)
        assertEquals(listOf(date.minusDays(1), date), windows.map { it.date })

        val budget = compute(
            mainUsed = 1_500L,
            usedByDate = (0L..5L).associate { date.minusDays(it) to 500L },
            at = secondDay,
        )
        assertEquals(listOf(date.minusDays(1), date), budget.days.map { it.date })
    }

    @Test
    fun `day of a reset starts at the reset`() {
        val reset = LocalDateTime.of(2023, 6, 1, 18, 0)
        val plan = plan(start = reset)
        val nextMorning = LocalDateTime.of(2023, 6, 2, 10, 0)

        val windows = BudgetCalculator.dayWindows(plan, nextMorning, lookbackDays = 3)
        assertEquals(
            listOf(
                BudgetWindow(LocalDate.of(2023, 6, 1), reset, LocalDate.of(2023, 6, 2).atStartOfDay()),
                BudgetWindow(
                    LocalDate.of(2023, 6, 2),
                    LocalDate.of(2023, 6, 2).atStartOfDay(),
                    LocalDate.of(2023, 6, 3).atStartOfDay(),
                ),
            ),
            windows,
        )

        val budget = compute(
            plan = plan,
            mainUsed = 0L,
            usedByDate = mapOf(LocalDate.of(2023, 6, 1) to 0L),
            at = LocalDateTime.of(2023, 6, 1, 20, 0),
        )
        assertEquals(1_000L, budget.today.allowance)
    }

    @Test
    fun `one day plan leaves whatever is unused`() {
        val budget = compute(
            plan = plan(size = 1_000L, interval = TimeInterval.DAY),
            mainUsed = 400L,
            usedByDate = mapOf(today to 400L),
        )

        assertEquals(DayBudget(today, allowance = 1_000L, used = 400L), budget.today)
    }
}
