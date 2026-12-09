package com.leekleak.trafficlight.model

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import app.cash.turbine.test
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.ui.history.DateParams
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
import org.robolectric.annotation.Config
import java.time.LocalDate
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
    fun `daysUsage flow emits correct data points`() = runTest {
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

        networkUsageManager.daysUsage(startDate, endDate, query1).test {
            val updated = awaitItem()
            assertEquals(1000L, updated[0].y1)
            
            awaitComplete()
        }
    }

    @Test
    fun `dayPeriods labels days and marks month starts`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            val periods = networkUsageManager.dayPeriods(LocalDate.of(2023, 9, 29), LocalDate.of(2023, 10, 3))

            assertEquals(4, periods.size)
            assertEquals(LocalDate.of(2023, 9, 29), periods[0].start)
            assertEquals(LocalDate.of(2023, 9, 30), periods[0].end)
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
    fun `weekPeriods emits one aligned period per week`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            val periods = networkUsageManager.weekPeriods(LocalDate.of(2023, 10, 2), LocalDate.of(2023, 10, 23))

            assertEquals(4, periods.size)
            assertEquals(LocalDate.of(2023, 10, 1), periods[0].start)
            assertEquals(LocalDate.of(2023, 10, 8), periods[0].end)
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
            assertEquals(LocalDate.of(2023, 9, 1), periods[0].start)
            assertEquals(LocalDate.of(2023, 10, 1), periods[0].end)
            assertEquals("September", periods[0].meta.label)
            assertEquals("2023", periods[0].meta.monthLabel)
            assertNull(periods[1].meta.monthLabel)
        } finally {
            Locale.setDefault(defaultLocale)
        }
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
                val bytes = if (queryIndex == DataType.Mobile.queryIndex) 500L else 50L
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

    @Test
    fun `getAllHourUsage groups usage by bucket start hour`() = runTest {
        val dateParams = mockk<DateParams>()
        val start = LocalDate.of(2023, 10, 1)
        val end = start.plusDays(1)
        every { dateParams.getStartEndDates() } returns Pair(start, end)
        every { dateParams.day } returns start

        val query1 = UsageQuery(DataType.Mobile)
        val query2 = UsageQuery(DataType.Wifi)

        val startTime = start.atStartOfDay().toTimestamp()

        // Mobile (queryIndex 0)
        every { networkStatsManager.querySummaryForDevice(0, any(), any(), any()) } answers {
            val s = it.invocation.args[2] as Long
            val e = it.invocation.args[3] as Long
            val bucket = NetworkStats.Bucket()
            if (s == startTime) {
                setBucketFields(bucket, uid = -1, txBytes = 1000L, rxBytes = 1000L, startTime = s, endTime = e)
            } else {
                setBucketFields(bucket, uid = -1, txBytes = 0, rxBytes = 0, startTime = s, endTime = e)
            }
            bucket
        }

        // Wifi (queryIndex 1)
        every { networkStatsManager.querySummaryForDevice(1, any(), any(), any()) } answers {
            val s = it.invocation.args[2] as Long
            val e = it.invocation.args[3] as Long
            val bucket = NetworkStats.Bucket()
            setBucketFields(bucket, uid = -1, txBytes = 0, rxBytes = 0, startTime = s, endTime = e)
            bucket
        }

        val result = networkUsageManager.getAllHourUsage(dateParams, query1, query2)

        assertEquals(12, result.size)
        // Bar for hour 00 carries the 2000 bytes from the 00:00-02:00 bucket
        assertEquals(2000L, result[0].usage.usage1)
        assertEquals(start.atTime(0, 0), result[0].start)
        assertEquals(start.atTime(2, 0), result[0].end)
    }

    @Test
    fun `getAllHourUsage creates bar at bucket's actual start hour`() = runTest {
        val dateParams = mockk<DateParams>()
        val start = LocalDate.of(2023, 10, 1)
        val end = start.plusDays(1)
        every { dateParams.getStartEndDates() } returns Pair(start, end)
        every { dateParams.day } returns start
        
        val query1 = UsageQuery(DataType.Mobile)
        val query2 = UsageQuery(DataType.Wifi)
        
        val dayStartTime = start.toTimestamp()
        val hours2 = 1000 * 60 * 60 * 2L
        
        // Bucket: 01:15 to 02:15 (Duration: 1 hour)
        val bucketStart = dayStartTime + (1 * 3600 + 15 * 60) * 1000L
        val bucketEnd = dayStartTime + (2 * 3600 + 15 * 60) * 1000L
        
        every { networkStatsManager.querySummaryForDevice(0, any(), any(), any()) } answers {
            val s = it.invocation.args[2] as Long
            val bucket = NetworkStats.Bucket()
            if (s == dayStartTime) {
                setBucketFields(bucket, uid = -1, txBytes = 500L, rxBytes = 500L, 
                    startTime = bucketStart, endTime = bucketEnd)
            } else {
                setBucketFields(bucket, uid = -1, txBytes = 0, rxBytes = 0, startTime = s, endTime = s + hours2)
            }
            bucket
        }

        every { networkStatsManager.querySummaryForDevice(1, any(), any(), any()) } answers {
            val s = it.invocation.args[2] as Long
            val bucket = NetworkStats.Bucket()
            setBucketFields(bucket, uid = -1, txBytes = 0, rxBytes = 0, startTime = s, endTime = s + hours2)
            bucket
        }

        val result = networkUsageManager.getAllHourUsage(dateParams, query1, query2)
        
        /**
         * The bucket (01:15 to 02:15) starts during hour 01, so the bar for
         * hour 01 carries its full 1000 bytes with the bucket's real bounds.
         */
        assertEquals(start.atTime(1, 15), result[1].start)
        assertEquals(start.atTime(2, 15), result[1].end)
        assertEquals(1000L, result[1].usage.usage1)
        assertEquals(0L, result[0].usage.usage1)
    }

    /**
     * Helper to set private/final fields on NetworkStats.Bucket using reflection.
     * This is necessary because Robolectric's shadow for Bucket doesn't always expose 
     * setters for all fields across all SDK versions.
     */
    private fun setBucketFields(bucket: NetworkStats.Bucket, uid: Int, txBytes: Long, rxBytes: Long, startTime: Long = 0, endTime: Long = 0) {
        val fields = NetworkStats.Bucket::class.java.declaredFields
        fields.forEach { field ->
            field.isAccessible = true
            try {
                when (field.name) {
                    "uid", "mUid" -> field.set(bucket, uid)
                    "txBytes", "mTxBytes" -> field.set(bucket, txBytes)
                    "rxBytes", "mRxBytes" -> field.set(bucket, rxBytes)
                    "startTimeStamp", "mStartTimeStamp", "mBeginTimeStamp" -> field.set(bucket, startTime)
                    "endTimeStamp", "mEndTimeStamp" -> field.set(bucket, endTime)
                }
            } catch (e: Exception) {
                // Ignore if field doesn't exist in this Android version
            }
        }
    }
}
