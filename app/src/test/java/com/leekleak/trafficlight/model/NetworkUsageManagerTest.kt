package com.leekleak.trafficlight.model

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.provider.Settings
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.core.util.toTimestamp
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Collections
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NetworkUsageManagerTest {

    private lateinit var networkStatsManager: NetworkStatsManager
    private lateinit var appManager: AppManager
    private lateinit var networkUsageManager: NetworkUsageManager

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        networkStatsManager = mockk(relaxed = true)
        appManager = mockk(relaxed = true)
        networkUsageManager = NetworkUsageManager(networkStatsManager, appManager)
    }

    @Test
    fun `totalDayUsage returns correct sum for given query`() = runTest {
        val startDate = LocalDate.of(2023, 10, 1)
        val dataUID = mockk<DataUID>()
        every { dataUID.uid } returns 1001
        every { dataUID.uidQuery } returns null
        val query = UsageQuery(dataType = DataType.Mobile, dataDirection = DataDirection.Bidirectional, dataUID = dataUID)
        
        val mockSummary = mockk<NetworkStats>(relaxed = true)
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } returns mockSummary
        
        var bucketCount = 0
        val bucketSlot = slot<NetworkStats.Bucket>()
        every { mockSummary.hasNextBucket() } answers { bucketCount < 2 }
        every { mockSummary.getNextBucket(capture(bucketSlot)) } answers {
            val bucket = bucketSlot.captured
            if (bucketCount == 0) {
                setBucketFields(bucket, uid = 1001, txBytes = 1000L, rxBytes = 2000L)
            } else {
                setBucketFields(bucket, uid = 1002, txBytes = 3000L, rxBytes = 4000L)
            }
            bucketCount++
            true
        }

        val result = networkUsageManager.totalDayUsage(query, startDate)
        
        // (1000 + 2000) + (3000 + 4000) = 10000
        assertEquals(10000L, result)
    }

    @Test
    fun `totalDayUsage filters by UID when uidQuery is not null`() = runTest {
        val startDate = LocalDate.of(2023, 10, 1)
        val dataUID = mockk<DataUID>()
        every { dataUID.uid } returns 1001
        every { dataUID.uidQuery } returns 1001 
        val query = UsageQuery(dataType = DataType.Mobile, dataDirection = DataDirection.Download, dataUID = dataUID)
        
        val mockSummary = mockk<NetworkStats>(relaxed = true)
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } returns mockSummary
        
        var bucketCount = 0
        val bucketSlot = slot<NetworkStats.Bucket>()
        every { mockSummary.hasNextBucket() } answers { bucketCount < 2 }
        every { mockSummary.getNextBucket(capture(bucketSlot)) } answers {
            val bucket = bucketSlot.captured
            if (bucketCount == 0) {
                setBucketFields(bucket, uid = 1001, txBytes = 1000L, rxBytes = 2000L)
            } else {
                setBucketFields(bucket, uid = 1002, txBytes = 3000L, rxBytes = 4000L)
            }
            bucketCount++
            true
        }

        val result = networkUsageManager.totalDayUsage(query, startDate)
        
        // Only uid 1001 rxBytes (Download) = 2000
        assertEquals(2000L, result)
    }

    @Test
    fun `getNetworkDataForType aggregates usage by UID`() = runTest {
        val mockSummary = mockk<NetworkStats>(relaxed = true)
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } returns mockSummary
        
        var bucketCount = 0
        val bucketSlot = slot<NetworkStats.Bucket>()
        every { mockSummary.hasNextBucket() } answers { bucketCount < 3 }
        every { mockSummary.getNextBucket(capture(bucketSlot)) } answers {
            val bucket = bucketSlot.captured
            when (bucketCount) {
                0 -> setBucketFields(bucket, uid = 1001, txBytes = 100L, rxBytes = 200L)
                1 -> setBucketFields(bucket, uid = 1001, txBytes = 50L, rxBytes = 50L)
                2 -> setBucketFields(bucket, uid = 1002, txBytes = 300L, rxBytes = 400L)
            }
            bucketCount++
            true
        }

        val result = networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.Mobile)
        
        assertEquals(2, result.size)
        val usage1001 = result.find { it.uid == 1001 }
        assertEquals(150L, usage1001?.upload)
        assertEquals(250L, usage1001?.download)
    }

    @Test
    fun `getNetworkDataForType merges both transports for all networks`() = runTest {
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } answers {
            val isMobile = it.invocation.args[0] as Int in DataType.Mobile.queryIndices
            val summary = mockk<NetworkStats>(relaxed = true)
            var bucketCount = 0
            every { summary.hasNextBucket() } answers { bucketCount < 2 }
            every { summary.getNextBucket(any()) } answers {
                val bucket = it.invocation.args[0] as NetworkStats.Bucket
                when {
                    bucketCount == 0 && isMobile -> setBucketFields(bucket, uid = 1001, txBytes = 1L, rxBytes = 2L)
                    bucketCount == 0 -> setBucketFields(bucket, uid = 1001, txBytes = 10L, rxBytes = 20L)
                    isMobile -> setBucketFields(bucket, uid = 1002, txBytes = 300L, rxBytes = 400L)
                    else -> setBucketFields(bucket, uid = 1003, txBytes = 5000L, rxBytes = 6000L)
                }
                bucketCount++
                true
            }
            summary
        }

        val result = networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.All)

        assertEquals(setOf(1001, 1002, 1003), result.map { it.uid }.toSet())
        val shared = result.single { it.uid == 1001 }
        assertEquals(11L, shared.upload)
        assertEquals(22L, shared.download)
        assertEquals(700L, result.single { it.uid == 1002 }.total)
        assertEquals(11000L, result.single { it.uid == 1003 }.total)
        assertEquals(emptyList<UsageData>(), networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.None))
    }

    @Test
    fun `getAllAppUsage totals cover every app without a filter`() = runTest {
        mockTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            0, 1000, UsageQuery(DataType.Mobile), UsageQuery(DataType.Wifi, DataDirection.Upload)
        )

        assertEquals(1003L, usage.totalUsage.usage.usage1)
        assertEquals(DirectionSplit(upload = 401L, download = 602L), usage.split1)
        assertEquals(4010L, usage.totalUsage.usage.usage2)
        assertEquals(DirectionSplit(upload = 4010L, download = 6020L), usage.split2)
    }

    @Test
    fun `getAllAppUsage totals only count the filtered app`() = runTest {
        mockTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            0, 1000, UsageQuery(DataType.Mobile, dataUID = DataUIDService(1001)), UsageQuery(DataType.None)
        )

        assertEquals(3L, usage.totalUsage.usage.usage1)
        assertEquals(DirectionSplit(upload = 1L, download = 2L), usage.split1)
        assertEquals(0L, usage.totalUsage.usage.usage2)
        assertEquals(2, usage.appUsages.size)
    }

    @Test
    fun `getAllAppUsage applies each query's own app filter`() = runTest {
        mockTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            0,
            1000,
            UsageQuery(DataType.Mobile, dataUID = DataUIDService(1001)),
            UsageQuery(DataType.Wifi, DataDirection.Download, DataUIDService(1002)),
        )

        assertEquals(3L, usage.totalUsage.usage.usage1)
        assertEquals(6000L, usage.totalUsage.usage.usage2)
        assertEquals(DirectionSplit(upload = 4000L, download = 6000L), usage.split2)
    }

    private fun mockTwoAppsPerTransport() {
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } answers {
            val scale = if (it.invocation.args[0] as Int in DataType.Mobile.queryIndices) 1L else 10L
            val summary = mockk<NetworkStats>(relaxed = true)
            var bucketCount = 0
            every { summary.hasNextBucket() } answers { bucketCount < 2 }
            every { summary.getNextBucket(any()) } answers {
                val bucket = it.invocation.args[0] as NetworkStats.Bucket
                if (bucketCount == 0) {
                    setBucketFields(bucket, uid = 1001, txBytes = 1L * scale, rxBytes = 2L * scale)
                } else {
                    setBucketFields(bucket, uid = 1002, txBytes = 400L * scale, rxBytes = 600L * scale)
                }
                bucketCount++
                true
            }
            summary
        }
    }

    @Test
    fun `getAppUsageBreakdown splits one uid by type, direction and state`() = runTest {
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } answers {
            val isMobile = it.invocation.args[0] as Int in DataType.Mobile.queryIndices
            val summary = mockk<NetworkStats>(relaxed = true)
            var bucketCount = 0
            every { summary.hasNextBucket() } answers { bucketCount < 4 }
            every { summary.getNextBucket(any()) } answers {
                val bucket = it.invocation.args[0] as NetworkStats.Bucket
                val scale = if (isMobile) 1L else 10L
                when (bucketCount) {
                    0 -> setBucketFields(bucket, uid = 1001, txBytes = 1L * scale, rxBytes = 2L * scale, state = NetworkStats.Bucket.STATE_FOREGROUND)
                    1 -> setBucketFields(bucket, uid = 1001, txBytes = 100L * scale, rxBytes = 200L * scale)
                    2 -> setBucketFields(bucket, uid = 1001, txBytes = 100L * scale, rxBytes = 200L * scale)
                    3 -> setBucketFields(bucket, uid = 1002, txBytes = 7000L, rxBytes = 7000L, state = NetworkStats.Bucket.STATE_FOREGROUND)
                }
                bucketCount++
                true
            }
            summary
        }

        val breakdown = networkUsageManager.getAppUsageBreakdown(1001, 0, 1000)

        assertEquals(true, breakdown.stateKnown)
        assertEquals(603L, breakdown.usage(DataType.Mobile))
        assertEquals(6030L, breakdown.usage(DataType.Wifi))
        assertEquals(6633L, breakdown.usage())
        assertEquals(2211L, breakdown.usage(direction = DataDirection.Upload))
        assertEquals(4422L, breakdown.usage(direction = DataDirection.Download))
        assertEquals(33L, breakdown.usage(state = DataState.Foreground))
        assertEquals(6600L, breakdown.usage(state = DataState.Background))
        assertEquals(20L, breakdown.usage(DataType.Wifi, DataDirection.Download, DataState.Foreground))
        assertEquals(402L, breakdown.usage(DataType.Mobile, DataDirection.Download, DataState.All))
    }

    @Test
    fun `getAppUsageBreakdown has no state split for other users`() = runTest {
        val summary = mockk<NetworkStats>(relaxed = true)
        every { summary.hasNextBucket() } returns false
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } returns summary
        every { networkStatsManager.querySummaryForDevice(any(), any(), any(), any()) } answers {
            NetworkStats.Bucket().also { setBucketFields(it, uid = 0, txBytes = 30L, rxBytes = 50L) }
        }

        val breakdown = networkUsageManager.getAppUsageBreakdown(AppManager.UID_OTHER_USERS, 0, 1000)

        assertEquals(false, breakdown.stateKnown)
        assertEquals(80L, breakdown.usage(DataType.Mobile))
        assertEquals(60L, breakdown.usage(direction = DataDirection.Upload))
        assertEquals(50L, breakdown.usage(DataType.Wifi, DataDirection.Download))
        assertEquals(0L, breakdown.usage(state = DataState.Foreground))
        assertEquals(0L, breakdown.usage(state = DataState.Background))
    }

    @Test
    fun `getAllAppUsage applies each query's own state filter`() = runTest {
        mockForegroundAndBackgroundUsage()

        val usage = networkUsageManager.getAllAppUsage(
            0,
            1000,
            UsageQuery(DataType.Mobile, dataState = DataState.Foreground),
            UsageQuery(DataType.Mobile, dataState = DataState.Background),
        )

        assertEquals(33L, usage.totalUsage.usage.usage1)
        assertEquals(DirectionSplit(upload = 11L, download = 22L), usage.split1)
        assertEquals(300L, usage.totalUsage.usage.usage2)
        assertEquals(DirectionSplit(upload = 100L, download = 200L), usage.split2)
        assertEquals(
            setOf(3L to 300L, 30L to 0L),
            usage.appUsages.map { it.usage.usage1 to it.usage.usage2 }.toSet()
        )
    }

    @Test
    fun `state filter leaves out usage only known from the device total`() = runTest {
        mockForegroundAndBackgroundUsage()

        fun List<UsageData>.uids() = map { it.uid }.toSet()
        val all = networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.Mobile)
        val foreground = networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.Mobile, DataState.Foreground)
        val background = networkUsageManager.getNetworkDataForType(0, 1000, null, DataType.Mobile, DataState.Background)

        assertEquals(setOf(1001, 1002, AppManager.UID_OTHER_USERS), all.uids())
        assertEquals(setOf(1001, 1002), foreground.uids())
        assertEquals(setOf(1001), background.uids())
    }

    @Test
    fun `totalUsage combines state, direction and app filters`() = runTest {
        mockForegroundAndBackgroundUsage()

        val query = UsageQuery(DataType.Mobile, DataDirection.Download, DataUIDService(1001), DataState.Foreground)

        assertEquals(2L, networkUsageManager.totalUsage(query, 0, 1000))
        assertEquals(200L, networkUsageManager.totalUsage(query.copy(dataState = DataState.Background), 0, 1000))
        assertEquals(202L, networkUsageManager.totalUsage(query.copy(dataState = DataState.All), 0, 1000))
    }

    private fun mockForegroundAndBackgroundUsage() {
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } answers {
            val summary = mockk<NetworkStats>(relaxed = true)
            var bucketCount = 0
            every { summary.hasNextBucket() } answers { bucketCount < 3 }
            every { summary.getNextBucket(any()) } answers {
                val bucket = it.invocation.args[0] as NetworkStats.Bucket
                when (bucketCount) {
                    0 -> setBucketFields(bucket, uid = 1001, txBytes = 1L, rxBytes = 2L, state = NetworkStats.Bucket.STATE_FOREGROUND)
                    1 -> setBucketFields(bucket, uid = 1001, txBytes = 100L, rxBytes = 200L)
                    2 -> setBucketFields(bucket, uid = 1002, txBytes = 10L, rxBytes = 20L, state = NetworkStats.Bucket.STATE_FOREGROUND)
                }
                bucketCount++
                true
            }
            summary
        }
        every { networkStatsManager.querySummaryForDevice(any(), any(), any(), any()) } answers {
            NetworkStats.Bucket().also { setBucketFields(it, uid = 0, txBytes = 5000L, rxBytes = 5000L) }
        }
    }

    @Test
    fun `daysUsage returns one value per day`() = runTest {
        val startDate = LocalDate.of(2023, 10, 1)
        val endDate = LocalDate.of(2023, 10, 2)
        val query1 = UsageQuery(DataType.Mobile)
        
        val mockSummary = mockk<NetworkStats>(relaxed = true)
        every { networkStatsManager.querySummary(any(), any(), any(), any()) } returns mockSummary
        
        var bucketCount = 0
        val bucketSlot = slot<NetworkStats.Bucket>()
        every { mockSummary.hasNextBucket() } answers { bucketCount < 1 }
        every { mockSummary.getNextBucket(capture(bucketSlot)) } answers {
            setBucketFields(bucketSlot.captured, uid = 1001, txBytes = 500L, rxBytes = 500L)
            bucketCount++
            true
        }

        val result = networkUsageManager.daysUsage(startDate, endDate, query1)
        assertEquals(1, result.size)
        assertEquals(1000L, result[0].y1)
    }

    @Test
    fun `dayPeriods labels days and marks month starts`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            val periods = networkUsageManager.dayPeriods(LocalDate.of(2023, 9, 29), LocalDate.of(2023, 10, 3))

            assertEquals(4, periods.size)
            assertEquals(LocalDate.of(2023, 9, 29).atStartOfDay(), periods[0].start)
            assertEquals(LocalDate.of(2023, 9, 30).atStartOfDay(), periods[0].end)
            assertEquals("29", periods[0].meta.label)
            assertEquals("September", periods[0].meta.monthLabel)
            assertNull(periods[1].meta.monthLabel)
            assertEquals("October", periods[2].meta.monthLabel)
            // 2023-10-01 is a Sunday, the US first day of week
            assertEquals(true, periods[2].meta.highlight)
            assertEquals(false, periods[3].meta.highlight)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `hourPeriods emits continuous two hour slots labelled by day`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "12")
        try {
            val periods = networkUsageManager.hourPeriods(
                startDate = LocalDate.of(2023, 9, 30),
                endDate = LocalDate.of(2023, 10, 2),
                until = LocalDateTime.of(2023, 10, 1, 5, 30),
            )

            assertEquals(15, periods.size)
            assertEquals(LocalDateTime.of(2023, 9, 30, 0, 0), periods[0].start)
            assertEquals(LocalDateTime.of(2023, 9, 30, 2, 0), periods[0].end)
            assertEquals("00", periods[0].meta.label)
            assertEquals("Sep 30", periods[0].meta.monthLabel)
            assertEquals(true, periods[0].meta.highlight)
            assertEquals("02", periods[1].meta.label)
            assertNull(periods[1].meta.monthLabel)
            assertEquals(false, periods[1].meta.highlight)
            assertEquals(LocalDateTime.of(2023, 10, 1, 0, 0), periods[12].start)
            assertEquals("Oct 1", periods[12].meta.monthLabel)
            assertEquals(LocalDateTime.of(2023, 10, 1, 4, 0), periods.last().start)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `weekPeriods emits one aligned period per week`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            val periods = networkUsageManager.weekPeriods(LocalDate.of(2023, 10, 2), LocalDate.of(2023, 10, 23))

            assertEquals(4, periods.size)
            assertEquals(LocalDate.of(2023, 10, 1).atStartOfDay(), periods[0].start)
            assertEquals(LocalDate.of(2023, 10, 8).atStartOfDay(), periods[0].end)
            assertEquals("40", periods[0].meta.label)
            assertEquals("October", periods[0].meta.monthLabel)
            assertNull(periods[1].meta.monthLabel)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `monthPeriods emits one period per month`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            val periods = networkUsageManager.monthPeriods(LocalDate.of(2023, 9, 15), LocalDate.of(2023, 12, 1))

            assertEquals(3, periods.size)
            assertEquals(LocalDate.of(2023, 9, 1).atStartOfDay(), periods[0].start)
            assertEquals(LocalDate.of(2023, 10, 1).atStartOfDay(), periods[0].end)
            assertEquals("September", periods[0].meta.label)
            assertEquals("2023", periods[0].meta.monthLabel)
            assertNull(periods[1].meta.monthLabel)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `indexContaining finds the period holding a time across timespans`() {
        val months = networkUsageManager.monthPeriods(LocalDate.of(2023, 9, 1), LocalDate.of(2023, 12, 1))
        val days = networkUsageManager.dayPeriods(LocalDate.of(2023, 10, 1), LocalDate.of(2023, 12, 1))
        val hours = networkUsageManager.hourPeriods(
            startDate = LocalDate.of(2023, 10, 1),
            endDate = LocalDate.of(2023, 12, 1),
            until = LocalDateTime.of(2023, 11, 30, 23, 0),
        )

        val november = LocalDateTime.of(2023, 11, 1, 0, 0)
        assertEquals(november, hours[hours.indexContaining(november)].start)
        assertEquals(november, days[days.indexContaining(november)].start)

        val afternoon = LocalDateTime.of(2023, 11, 5, 14, 0)
        assertEquals(november, months[months.indexContaining(afternoon)].start)
        assertEquals(LocalDateTime.of(2023, 11, 5, 0, 0), days[days.indexContaining(afternoon)].start)

        assertEquals(0, days.indexContaining(LocalDateTime.of(2023, 9, 15, 0, 0)))
        assertEquals(hours.lastIndex, hours.indexContaining(LocalDateTime.of(2024, 1, 1, 0, 0)))
    }

    @Test
    fun `periodUsage queries both series over the period bounds`() = runTest {
        val period = networkUsageManager.weekPeriods(LocalDate.of(2023, 10, 2), LocalDate.of(2023, 10, 3))[0]
        val query1 = UsageQuery(DataType.Mobile)
        val query2 = UsageQuery(DataType.Wifi)

        // Both series are queried concurrently on IO threads
        val starts = Collections.synchronizedList(mutableListOf<Long>())
        val ends = Collections.synchronizedList(mutableListOf<Long>())
        every { networkStatsManager.querySummary(any(), any(), capture(starts), capture(ends)) } answers {
            val queryIndex = it.invocation.args[0] as Int
            val summary = mockk<NetworkStats>(relaxed = true)
            var consumed = false
            every { summary.hasNextBucket() } answers { !consumed }
            every { summary.getNextBucket(any()) } answers {
                val bytes = if (queryIndex in DataType.Mobile.queryIndices) 500L else 50L
                setBucketFields(it.invocation.args[0] as NetworkStats.Bucket, uid = 1001, txBytes = bytes, rxBytes = bytes)
                consumed = true
                true
            }
            summary
        }

        val value = networkUsageManager.periodUsage(period, query1, query2)

        assertEquals(1000L, value.y1)
        assertEquals(100L, value.y2)
        assertEquals(setOf(period.start.toTimestamp()), starts.toSet())
        assertEquals(setOf(period.end.toTimestamp()), ends.toSet())
    }

    @Test
    fun `periodUsage leaves missing series at zero`() = runTest {
        val period = networkUsageManager.dayPeriods(LocalDate.of(2023, 10, 1), LocalDate.of(2023, 10, 2))[0]

        val value = networkUsageManager.periodUsage(period, usageQuery1 = null, usageQuery2 = null)

        assertEquals(0L, value.y1)
        assertEquals(0L, value.y2)
    }

    /**
     * Helper to set private/final fields on NetworkStats.Bucket using reflection.
     * This is necessary because Robolectric's shadow for Bucket doesn't always expose 
     * setters for all fields across all SDK versions.
     */
    private fun setBucketFields(
        bucket: NetworkStats.Bucket,
        uid: Int,
        txBytes: Long,
        rxBytes: Long,
        startTime: Long = 0,
        endTime: Long = 0,
        state: Int = NetworkStats.Bucket.STATE_DEFAULT,
    ) {
        val fields = NetworkStats.Bucket::class.java.declaredFields
        fields.forEach { field ->
            field.isAccessible = true
            try {
                when (field.name) {
                    "uid", "mUid" -> field.set(bucket, uid)
                    "txBytes", "mTxBytes" -> field.set(bucket, txBytes)
                    "rxBytes", "mRxBytes" -> field.set(bucket, rxBytes)
                    "state", "mState" -> field.set(bucket, state)
                    "startTimeStamp", "mStartTimeStamp", "mBeginTimeStamp" -> field.set(bucket, startTime)
                    "endTimeStamp", "mEndTimeStamp" -> field.set(bucket, endTime)
                }
            } catch (e: Exception) {
                // Ignore if field doesn't exist in this Android version
            }
        }
    }
}
