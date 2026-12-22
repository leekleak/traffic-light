package com.leekleak.trafficlight.model

import com.leekleak.core.util.DataSize
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanExtra
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.testing.FakeDataPlanDao
import com.leekleak.trafficlight.testing.FakeNetworkStats
import com.leekleak.trafficlight.testing.TestClock
import com.leekleak.trafficlight.testing.UtcRule
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
class DataPlanManagerTest {
    @get:Rule val utc = UtcRule()

    private val bucketStart = LocalDateTime.of(2023, 10, 15, 12, 0)
    private val clock = TestClock(bucketStart.plusHours(1))
    private val stats = FakeNetworkStats()
    private val dao = FakeDataPlanDao()
    private val dataPlanManager = DataPlanManager(dao, stats.networkUsageManager, clock)

    @Before
    fun setUp() {
        mockkStatic(KeyStore::class)
        every { KeyStore.getInstance(any<String>()) } returns mockk(relaxed = true)
        mockkObject(CryptoManager)
        every { CryptoManager.decrypt(any()) } answers { firstArg() }
        every { CryptoManager.encrypt(any()) } answers { firstArg() }
        every { CryptoManager.hashIdentifier(any()) } answers { firstArg() }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `snapshot equality ignores computedAt`() {
        val snapshot = DataPlanSnapshot(mainDataUsed = 100L, computedAt = 1L)

        assertEquals(snapshot, snapshot.copy(computedAt = 2L))
        assertEquals(snapshot.hashCode(), snapshot.copy(computedAt = 2L).hashCode())
    }

    @Test
    fun `refresh persists updated plans and caches snapshots`() = runTest {
        val plan = testPlan(mainDataUsed = 123L)
        dao.add(plan)

        val results = dataPlanManager.refresh()

        assertEquals(1, results.size)
        assertEquals(123L, results.first().snapshot.mainDataUsed)
        assertEquals(results.first().plan, dao.plans.value.first())
        assertEquals(results.first().snapshot, dataPlanManager.snapshots.value[plan.hashedSubscriberID])
    }

    @Test
    fun `getSnapshot is cached until it gets old or the plan changes`() = runTest {
        val plan = testPlan()
        suspend fun shownUsage(plan: DataPlan) = dataPlanManager.getSnapshot(plan).mainDataUsed

        assertEquals(0L, shownUsage(plan))

        recordUsage(clock.now, 100L)
        assertEquals(0L, shownUsage(plan))

        clock.now = clock.now.plusSeconds(6)
        assertEquals(100L, shownUsage(plan))

        val changed = plan.copy(mainDataUsed = 42L, lastUpdateStamp = bucketStart.toTimestamp())
        dataPlanManager.addPlan(changed)
        assertEquals(142L, shownUsage(changed))
    }

    @Test
    fun `refreshPlan returns null for a missing plan`() = runTest {
        assertNull(dataPlanManager.refreshPlan("missing"))
    }

    @Test
    fun `resetPlan clears settings but keeps the SIM assignment`() = runTest {
        val plan = testPlan(mainDataUsed = 123L).copy(
            simIndex = 1,
            carrierName = "Carrier",
            configured = true,
            notification = true,
            note = "note",
        )
        dao.add(plan)

        dataPlanManager.resetPlan(plan.hashedSubscriberID)

        val reset = dao.plans.value.single()
        val expected = DataPlan(
            hashedSubscriberID = plan.hashedSubscriberID,
            encryptedSubscriberID = plan.encryptedSubscriberID,
            simIndex = 1,
            carrierName = "Carrier",
            createdAt = reset.createdAt,
        )
        assertEquals(expected, reset)
    }

    @Test
    fun `saved plan shows the entered usage when everything goes to the main plan`() = runTest {
        recordUsage(clock.now, 300L)

        assertSavedUsageIsShown(main = 5000L)
        assertSavedUsageIsShown(main = 0L)
        assertSavedUsageIsShown(main = 5000L, extra = 1000L)
    }

    @Test
    fun `saved plan shows the entered usage when an extra has room for the recent usage`() = runTest {
        recordUsage(clock.now, 300L)

        assertSavedUsageIsShown(main = 5000L, extra = 0L)
    }

    @Test
    fun `saved plan shows the entered usage when an extra has less room than the recent usage`() = runTest {
        recordUsage(clock.now, 300L)

        assertSavedUsageIsShown(main = 5000L, extra = 900L)
    }

    @Test
    fun `usage after saving is added on top of the entered usage`() = runTest {
        recordUsage(clock.now, 300L)
        val saved = dataPlanManager.saveConfiguredPlan(enteredPlan(main = 5000L, extra = 900L))

        recordUsage(bucketStart.plusHours(2), 150L)
        clock.now = bucketStart.plusHours(5)
        val snapshot = dataPlanManager.getSnapshot(saved)

        assertEquals(1000L, snapshot.extras.single().dataUsed)
        assertEquals(5050L, snapshot.mainDataUsed)
    }

    private suspend fun assertSavedUsageIsShown(main: Long, extra: Long? = null) {
        val saved = dataPlanManager.saveConfiguredPlan(enteredPlan(main, extra))
        val snapshot = dataPlanManager.getSnapshot(saved)

        assertEquals(main to listOfNotNull(extra), snapshot.mainDataUsed to snapshot.extras.map { it.dataUsed })
    }

    private fun enteredPlan(main: Long, extra: Long?) = testPlan(mainDataUsed = main).copy(
        mainDataSize = DataSize(10_000L),
        extras = listOfNotNull(extra).map {
            DataPlanExtra(
                dataAmount = DataSize(1000L),
                dataUsed = it,
                startStamp = LocalDate.of(2023, 10, 1).toTimestamp(),
                expiryStamp = LocalDate.of(2023, 11, 1).toTimestamp(),
            )
        },
        lastUpdateStamp = bucketStart.toTimestamp(),
    )

    private fun testPlan(mainDataUsed: Long = 0L): DataPlan = DataPlan(
        hashedSubscriberID = "hash",
        encryptedSubscriberID = "subscriber",
        simIndex = 0,
        startDate = LocalDate.of(2023, 10, 1).atStartOfDay().toTimestamp(),
        mainDataUsed = mainDataUsed,
        lastUpdateStamp = 0L
    )

    private fun recordUsage(at: LocalDateTime, bytes: Long) =
        stats.record(DataType.Mobile, at, download = bytes, subscriberId = "subscriber")
}
