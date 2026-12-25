package com.leekleak.trafficlight.database

import com.leekleak.core.util.DataSize
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.testing.FakeNetworkStats
import com.leekleak.trafficlight.testing.UtcRule
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyStore
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataPlanTest {
    @get:Rule val utc = UtcRule()

    private val stats = FakeNetworkStats()
    private val networkUsageManager = stats.networkUsageManager

    private val oct1 = LocalDate.of(2023, 10, 1).atStartOfDay()
    private val nov1 = LocalDate.of(2023, 11, 1).atStartOfDay()
    private val dec1 = LocalDate.of(2023, 12, 1).atStartOfDay()
    private val oct15 = LocalDateTime.of(2023, 10, 15, 12, 0)

    @Before
    fun setUp() {
        // Mock dependencies of CryptoManager initializer to prevent ExceptionInInitializerError
        mockkStatic(KeyStore::class)
        every { KeyStore.getInstance(any<String>()) } returns mockk(relaxed = true)

        mockkObject(CryptoManager)
        every { CryptoManager.decrypt(any()) } answers { firstArg() }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun octoberPlan(
        mainDataUsed: Long = 0L,
        extras: List<DataPlanExtra> = emptyList(),
        lastUpdate: LocalDateTime = oct1,
        recurring: Boolean = false,
    ) = DataPlan(
        hashedSubscriberID = "hash",
        encryptedSubscriberID = "enc",
        startDate = oct1.toTimestamp(),
        recurring = recurring,
        mainDataSize = DataSize(5000L),
        mainDataUsed = mainDataUsed,
        mainStartStamp = oct1.toTimestamp(),
        mainExpiryStamp = nov1.toTimestamp(),
        extras = extras,
        lastUpdateStamp = lastUpdate.toTimestamp(),
    )

    private fun extra(id: String, amount: Long, expiry: LocalDateTime) = DataPlanExtra(
        id = id,
        dataAmount = DataSize(amount),
        startStamp = oct1.toTimestamp(),
        expiryStamp = expiry.toTimestamp(),
    )

    private fun recordUsage(at: LocalDateTime, bytes: Long) =
        stats.record(DataType.Mobile, at, download = bytes, subscriberId = "enc")

    private fun DataPlan.extraUsage(id: String) = extras.single { it.id == id }.dataUsed

    @Test
    fun `first update only counts usage from the current period`() = runTest {
        recordUsage(oct1.minusDays(1), 700L)
        recordUsage(LocalDateTime.of(2023, 10, 10, 10, 0), 300L)
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "enc",
            startDate = oct1.toTimestamp(),
        )

        val updated = plan.updateUsage(networkUsageManager, oct15)!!

        assertEquals(300L, updated.mainDataUsed)
        assertEquals(oct1.toTimestamp(), updated.mainStartStamp)
        assertEquals(nov1.toTimestamp(), updated.mainExpiryStamp)
    }

    @Test
    fun `updateUsage distributes usage to extras first then main plan`() = runTest {
        recordUsage(oct15.minusDays(1), 1500L)
        val plan = octoberPlan(extras = listOf(extra("extra", 1000L, expiry = oct15.plusDays(1))))

        val updated = plan.updateUsage(networkUsageManager, oct15)!!

        assertEquals(1000L, updated.extraUsage("extra"))
        assertEquals(500L, updated.mainDataUsed)
    }

    @Test
    fun `updateUsage marks extras as expired when time is up`() = runTest {
        val plan = octoberPlan(extras = listOf(extra("extra", 1000L, expiry = oct15.minusHours(1))))

        val updated = plan.updateUsage(networkUsageManager, oct15)!!

        assertTrue(updated.extras.single().expired)
    }

    @Test
    fun `cycle reset clears main usage and moves to the new period`() = runTest {
        val updated = octoberPlan(mainDataUsed = 2000L)
            .updateUsage(networkUsageManager, LocalDateTime.of(2023, 11, 15, 12, 0))!!

        assertEquals(nov1.toTimestamp(), updated.mainStartStamp)
        assertEquals(0L, updated.mainDataUsed)
        assertEquals("Only recurring plans roll over", 0, updated.extras.size)
        assertEquals(nov1.toTimestamp(), updated.lastUpdateStamp)
    }

    @Test
    fun `recurring plan rolls unused data over into an extra on reset`() = runTest {
        val updated = octoberPlan(mainDataUsed = 2000L, recurring = true)
            .updateUsage(networkUsageManager, LocalDateTime.of(2023, 11, 1, 12, 0))!!

        assertEquals(0L, updated.mainDataUsed)
        assertEquals(nov1.toTimestamp(), updated.mainStartStamp)
        assertEquals(dec1.toTimestamp(), updated.mainExpiryStamp)

        val rollover = updated.extras.single()
        assertEquals(3000L, rollover.dataAmount.byteValue)
        assertEquals(nov1.toTimestamp(), rollover.startStamp)
        assertEquals(dec1.toTimestamp(), rollover.expiryStamp)
    }

    @Test
    fun `snapshot includes all usage of the bucket in progress`() = runTest {
        recordUsage(oct15.plusMinutes(30), 500L)
        val plan = octoberPlan(mainDataUsed = 1000L, lastUpdate = oct15)

        val snapshot = plan.getUsageSnapshot(networkUsageManager, oct15.plusHours(1))!!

        assertEquals(1500L, snapshot.mainDataUsed)
    }

    @Test
    fun `extra expiring sooner is used up first`() = runTest {
        recordUsage(oct15.minusDays(1), 1500L)
        val plan = octoberPlan(
            extras = listOf(
                extra("later", 1000L, expiry = oct15.plusDays(2)),
                extra("sooner", 1000L, expiry = oct15.plusDays(1)),
            )
        )

        val updated = plan.updateUsage(networkUsageManager, oct15)!!

        assertEquals(1000L, updated.extraUsage("sooner"))
        assertEquals(500L, updated.extraUsage("later"))
    }

    @Test
    fun `usage is attributed across an extra expiry and a cycle reset`() = runTest {
        val extraAExpiry = LocalDateTime.of(2023, 10, 20, 12, 0)
        var plan = octoberPlan(
            mainDataUsed = 500L,
            extras = listOf(
                extra("A", 1000L, expiry = extraAExpiry),
                extra("B", 2000L, expiry = LocalDateTime.of(2023, 11, 5, 12, 0)),
            ),
            lastUpdate = oct15,
        )

        recordUsage(LocalDateTime.of(2023, 10, 16, 10, 0), 600L)
        plan = plan.updateUsage(networkUsageManager, LocalDateTime.of(2023, 10, 18, 12, 0))!!

        assertEquals(600L, plan.extraUsage("A"))
        assertEquals(500L, plan.mainDataUsed)

        recordUsage(extraAExpiry.minusDays(1), 450L) // 400 fill up A, 50 spill into B
        recordUsage(extraAExpiry.plusDays(1), 600L)
        plan = plan.updateUsage(networkUsageManager, LocalDateTime.of(2023, 10, 22, 12, 0))!!

        assertEquals(1000L, plan.extraUsage("A"))
        assertTrue(plan.extras.single { it.id == "A" }.expired)
        assertEquals(650L, plan.extraUsage("B"))
        assertEquals(500L, plan.mainDataUsed)

        recordUsage(LocalDateTime.of(2023, 11, 2, 6, 0), 300L)
        plan = plan.updateUsage(networkUsageManager, LocalDateTime.of(2023, 11, 2, 12, 0))!!

        assertEquals(0L, plan.mainDataUsed)
        assertEquals(nov1.toTimestamp(), plan.mainStartStamp)
        assertEquals(950L, plan.extraUsage("B"))
    }

    @Test
    fun `snapshot fills extras before the main plan`() = runTest {
        recordUsage(oct15.plusMinutes(30), 1500L)
        val plan = octoberPlan(
            mainDataUsed = 1000L,
            extras = listOf(extra("extra", 1000L, expiry = nov1)),
            lastUpdate = oct15,
        )

        val snapshot = plan.getUsageSnapshot(networkUsageManager, oct15.plusHours(1))!!

        assertEquals(1000L, snapshot.extras.single().dataUsed)
        assertEquals(1500L, snapshot.mainDataUsed)
    }

    @Test
    fun `next reset is never in the past for an anchor on the 31st`() {
        val now = LocalDateTime.of(2026, 12, 30, 12, 0)
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "enc",
            startDate = LocalDate.of(2026, 10, 31).atStartOfDay().toTimestamp(),
        )

        assertEquals(LocalDate.of(2026, 11, 30).atStartOfDay(), plan.getStartDate(next = false, at = now))
        assertEquals(LocalDate.of(2026, 12, 31).atStartOfDay(), plan.getStartDate(next = true, at = now))
        assertFalse(plan.getRemainingDuration(now).isNegative)
    }

    @Test
    fun `clamped end of short month starts a new period`() {
        val now = LocalDateTime.of(2027, 2, 28, 12, 0)
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "enc",
            startDate = LocalDate.of(2027, 1, 31).atStartOfDay().toTimestamp(),
        )

        assertEquals(LocalDate.of(2027, 2, 28).atStartOfDay(), plan.getStartDate(next = false, at = now))
        assertEquals(LocalDate.of(2027, 3, 31).atStartOfDay(), plan.getStartDate(next = true, at = now))
    }

    @Test
    fun `stored period follows the anchor across a short month`() = runTest {
        val anchor = LocalDate.of(2027, 1, 31).atStartOfDay()
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "enc",
            startDate = anchor.toTimestamp(),
            mainStartStamp = anchor.toTimestamp(),
            mainExpiryStamp = LocalDate.of(2027, 2, 28).atStartOfDay().toTimestamp(),
            lastUpdateStamp = LocalDateTime.of(2027, 2, 10, 12, 0).toTimestamp(),
            configured = true,
        )

        val updated = plan.updateUsage(networkUsageManager, LocalDateTime.of(2027, 4, 15, 12, 0))!!

        assertEquals(LocalDate.of(2027, 3, 31).atStartOfDay().toTimestamp(), updated.mainStartStamp)
        assertEquals(LocalDate.of(2027, 4, 30).atStartOfDay().toTimestamp(), updated.mainExpiryStamp)
    }

    @Test
    fun `custom day period before anchor rolls back a full period`() {
        val now = LocalDateTime.of(2026, 12, 9, 12, 0)
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "enc",
            startDate = LocalDate.of(2026, 12, 20).atStartOfDay().toTimestamp(),
            interval = TimeInterval.DAY,
            intervalMultiplier = 7,
        )

        assertEquals(LocalDate.of(2026, 12, 6).atStartOfDay(), plan.getStartDate(next = false, at = now))
        assertEquals(LocalDate.of(2026, 12, 13).atStartOfDay(), plan.getStartDate(next = true, at = now))
    }
}
