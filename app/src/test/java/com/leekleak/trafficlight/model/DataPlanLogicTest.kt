package com.leekleak.trafficlight.model

import com.leekleak.core.util.DataSize
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.CryptoManager
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.database.DataType
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataPlanLogicTest {
    private lateinit var networkUsageManager: NetworkUsageManager
    private lateinit var logic: DataPlanLogic

    private val now = LocalDateTime.of(2023, 6, 11, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() {
        networkUsageManager = mockk(relaxed = true)
        logic = DataPlanLogic(networkUsageManager)

        // Mock dependencies of CryptoManager initializer to prevent ExceptionInInitializerError
        mockkStatic(java.security.KeyStore::class)
        every { java.security.KeyStore.getInstance(any<String>()) } returns mockk(relaxed = true)

        mockkObject(CryptoManager)
        every { CryptoManager.decrypt(any()) } answers { firstArg() }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `getBudget queries each day and skips excluded apps`() = runTest {
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "subscriber",
            startDate = LocalDate.of(2023, 6, 1).atStartOfDay().toTimestamp(),
            mainDataSize = DataSize(30_000L),
            excludedApps = listOf(42),
        )
        val todayStart = today.toTimestamp()
        val yesterdayStart = today.minusDays(1).toTimestamp()
        val tomorrowStart = today.plusDays(1).toTimestamp()

        coEvery {
            networkUsageManager.getNetworkDataForType(todayStart, tomorrowStart, "subscriber", DataType.Mobile)
        } returns listOf(
            UsageData(upload = 100L, download = 100L, uid = 1),
            UsageData(upload = 5_000L, download = 5_000L, uid = 42),
        )
        coEvery {
            networkUsageManager.getNetworkDataForType(yesterdayStart, todayStart, "subscriber", DataType.Mobile)
        } returns listOf(UsageData(upload = 0L, download = 300L, uid = 1))

        val budget = logic.getBudget(
            dataPlan = plan,
            snapshot = DataPlanSnapshot(mainDataUsed = 9_500L),
            lookbackDays = 1,
            now = now,
        )!!

        assertEquals(
            listOf(
                DayBudget(today.minusDays(1), allowance = 1_000L, used = 300L),
                DayBudget(today, allowance = 1_035L, used = 200L),
            ),
            budget.days,
        )
        coVerify(exactly = 2) { networkUsageManager.getNetworkDataForType(any(), any(), any(), any()) }
    }

    @Test
    fun `getBudget is null if any day can't be read`() = runTest {
        val plan = DataPlan(
            hashedSubscriberID = "hash",
            encryptedSubscriberID = "subscriber",
            startDate = LocalDate.of(2023, 6, 1).atStartOfDay().toTimestamp(),
            mainDataSize = DataSize(30_000L),
        )
        coEvery { networkUsageManager.getNetworkDataForType(any(), any(), any(), any()) } returns emptyList() andThen null

        assertNull(logic.getBudget(plan, DataPlanSnapshot(), lookbackDays = 1, now = now))
    }
}
