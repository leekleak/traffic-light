package com.leekleak.trafficlight.model

import com.leekleak.core.util.fromTimestamp
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanExtra
import com.leekleak.trafficlight.database.DataPlanSnapshot
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.min

data class DayBudget(
    val date: LocalDate,
    val allowance: Long,
    val used: Long,
) {
    val remaining: Long
        get() = (allowance - used).coerceAtLeast(0L)

    val isOvershot: Boolean
        get() = allowance in 1..used
}

/**
 * @param days Should be ordered with the oldest first and today last.
 */
data class PlanBudget(
    val days: List<DayBudget>,
) {
    val today: DayBudget
        get() = days.last()
}

data class BudgetWindow(
    val date: LocalDate,
    val start: LocalDateTime,
    val end: LocalDateTime,
)

object BudgetCalculator {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun dayWindows(plan: DataPlan, now: LocalDateTime, lookbackDays: Int = 0): List<BudgetWindow> {
        val periodStart = plan.getStartDate(at = now)
        val today = now.toLocalDate()
        return (lookbackDays downTo 0).mapNotNull { dayWindow(today.minusDays(it.toLong()), periodStart) }
    }
    
    fun compute(
        plan: DataPlan,
        snapshot: DataPlanSnapshot,
        usedByDate: Map<LocalDate, Long>,
        now: LocalDateTime,
    ): PlanBudget {
        val periodStart = plan.getStartDate(at = now)
        val periodEnd = plan.getStartDate(next = true, at = now)
        val nowStamp = now.toTimestamp()
        val today = now.toLocalDate()

        var ledger = Ledger(plan.mainDataSize.byteValue, snapshot.mainDataUsed, snapshot.extras)
        val days = ArrayDeque<DayBudget>()

        var date = today
        while (true) {
            val window = dayWindow(date, periodStart) ?: break
            val used = usedByDate[date] ?: if (date == today) 0L else break
            val windowStart = window.start.toTimestamp()
            val asOf = min(window.end.toTimestamp(), nowStamp)

            val [atStart, charged] = ledger.rewind(used, windowStart, asOf)
            days.addFirst(
                DayBudget(
                    date = date,
                    allowance = atStart.dailyRate(window.start, periodEnd, startedBefore = asOf),
                    used = charged,
                )
            )
            ledger = atStart
            date = date.minusDays(1)
        }

        return PlanBudget(days.toList())
    }

    private fun dayWindow(date: LocalDate, periodStart: LocalDateTime): BudgetWindow? {
        val end = date.plusDays(1).atStartOfDay()
        if (end <= periodStart) return null
        return BudgetWindow(date, maxOf(date.atStartOfDay(), periodStart), end)
    }

    private fun daysLeft(from: LocalDateTime, until: LocalDateTime): Long =
        ((Duration.between(from, until).toMillis() + DAY_MS - 1) / DAY_MS).coerceAtLeast(1L)

    private val DataPlanExtra.limited: Boolean
        get() = dataAmount.byteValue > 0L

    private class Ledger(
        val mainSize: Long,
        val mainUsed: Long,
        val extras: List<DataPlanExtra>,
    ) {
        fun dailyRate(
            from: LocalDateTime,
            periodEnd: LocalDateTime,
            startedBefore: Long,
        ): Long {
            val liveAfter = from.toTimestamp()
            val main = if (mainSize > 0L) {
                (mainSize - mainUsed).coerceAtLeast(0L) / daysLeft(from, periodEnd)
            } else {
                0L
            }
            return main + extras
                .filter { it.limited && it.expiryStamp > liveAfter && it.startStamp < startedBefore }
                .sumOf { it.dataRemaining / daysLeft(from, fromTimestamp(it.expiryStamp)) }
        }

        fun rewind(usage: Long, windowStart: Long, asOf: Long): Pair<Ledger, Long> {
            val order = extras.indices
                .filter { extras[it].startStamp < asOf && extras[it].expiryStamp > windowStart }
                .sortedBy { extras[it].expiryStamp }
            val consuming = order.indexOfFirst {
                extras[it].expiryStamp >= asOf && extras[it].dataRemaining > 0L
            }

            var left = usage.coerceAtLeast(0L)
            var charged = 0L
            var newMainUsed = mainUsed
            val newExtras = extras.toMutableList()

            if (consuming == -1) {
                val returned = min(left, mainUsed.coerceAtLeast(0L))
                newMainUsed -= returned
                left -= returned
                if (mainSize > 0L) charged += returned
            }
            val lastExtra = if (consuming == -1) order.lastIndex else consuming
            for (i in lastExtra downTo 0) {
                val extra = extras[order[i]]
                val returned = min(left, extra.dataUsed.coerceAtLeast(0L))
                newExtras[order[i]] = extra.copy(dataUsed = extra.dataUsed - returned)
                left -= returned
                if (extra.limited) charged += returned
            }

            return Ledger(mainSize, newMainUsed, newExtras) to charged
        }
    }
}
