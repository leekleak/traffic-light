package com.leekleak.trafficlight.model

import android.provider.Settings
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.testing.FakeNetworkStats
import com.leekleak.trafficlight.testing.FakeNetworkStats.Denial
import com.leekleak.trafficlight.testing.UtcRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NetworkUsageManagerTest {

    @get:Rule val utc = UtcRule()

    private val stats = FakeNetworkStats()
    private val networkUsageManager = stats.networkUsageManager

    private val day = LocalDate.of(2023, 10, 1)
    private val noon = day.atTime(12, 0)
    private val start get() = day.toTimestamp()
    private val end get() = day.plusDays(1).toTimestamp()

    @Test
    fun `totalDayUsage sums every app on that day`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 1000L, download = 2000L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 3000L, download = 4000L, uid = 1002)
        stats.record(DataType.Mobile, noon.minusDays(1), upload = 9000L)
        stats.record(DataType.Mobile, noon.plusDays(1), upload = 9000L)

        assertEquals(10000L, networkUsageManager.totalDayUsage(UsageQuery(DataType.Mobile), day))
    }

    @Test
    fun `usage is null instead of zero while access is denied`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 1000L)
        val query = UsageQuery(DataType.Mobile)

        for (denial in Denial.entries - Denial.None) {
            stats.denial = denial
            val message = denial.name

            assertNull(message, networkUsageManager.getNetworkDataForType(start, end, null, DataType.All))
            assertNull(message, networkUsageManager.totalDayUsage(query, day))
            assertNull(message, networkUsageManager.daysUsage(day, day.plusDays(2), query))
            assertNull(message, networkUsageManager.getAllAppUsage(start, end, query, UsageQuery(DataType.None)))
            assertNull(message, networkUsageManager.getAppUsageBreakdown(AppManager.UID_OTHER_USERS, start, end))
        }
    }

    @Test
    fun `queries without a device total are null while access is denied`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 1000L)

        for (denial in listOf(Denial.EveryQuery, Denial.ReadingBuckets)) {
            stats.denial = denial
            val message = denial.name

            assertNull(message, networkUsageManager.getNetworkDataForType(start, end, null, DataType.Mobile, DataState.Foreground))
            assertNull(message, networkUsageManager.getAppUsageBreakdown(1001, start, end))
            assertNull(message, networkUsageManager.lastFinishedBucketEnd(DataType.Mobile.queryIndices.single(), null, start, end))
        }
    }

    @Test
    fun `hourly usage is null while access is denied`() = runTest {
        stats.denial = Denial.DeviceTotal

        assertNull(networkUsageManager.getNetworkDataForTypeHourly(start, end, null, DataType.Mobile, uid = null))
    }

    @Test
    fun `totalDayUsage filters by app and direction`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 1000L, download = 2000L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 3000L, download = 4000L, uid = 1002)

        val query = UsageQuery(DataType.Mobile, DataDirection.Download, DataUIDService(1001))

        assertEquals(2000L, networkUsageManager.totalDayUsage(query, day))
    }

    @Test
    fun `getNetworkDataForType aggregates usage by UID`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 100L, download = 200L, uid = 1001, state = DataState.Foreground)
        stats.record(DataType.Mobile, noon, upload = 50L, download = 50L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 300L, download = 400L, uid = 1002)

        val result = networkUsageManager.getNetworkDataForType(start, end, null, DataType.Mobile)!!

        assertEquals(2, result.size)
        val usage1001 = result.single { it.uid == 1001 }
        assertEquals(150L, usage1001.upload)
        assertEquals(250L, usage1001.download)
    }

    @Test
    fun `getNetworkDataForType merges both transports for all networks`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 1L, download = 2L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 300L, download = 400L, uid = 1002)
        stats.record(DataType.Wifi, noon, upload = 10L, download = 20L, uid = 1001)
        stats.record(DataType.Wifi, noon, upload = 5000L, download = 6000L, uid = 1003)

        val result = networkUsageManager.getNetworkDataForType(start, end, null, DataType.All)!!

        assertEquals(setOf(1001, 1002, 1003), result.map { it.uid }.toSet())
        val shared = result.single { it.uid == 1001 }
        assertEquals(11L, shared.upload)
        assertEquals(22L, shared.download)
        assertEquals(700L, result.single { it.uid == 1002 }.total)
        assertEquals(11000L, result.single { it.uid == 1003 }.total)
        assertEquals(emptyList<UsageData>(), networkUsageManager.getNetworkDataForType(start, end, null, DataType.None))
    }

    @Test
    fun `getAllAppUsage totals cover every app without a filter`() = runTest {
        recordTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            start, end, UsageQuery(DataType.Mobile), UsageQuery(DataType.Wifi, DataDirection.Upload)
        )!!

        assertEquals(1003L, usage.totalUsage.usage.usage1)
        assertEquals(DirectionSplit(upload = 401L, download = 602L), usage.split1)
        assertEquals(4010L, usage.totalUsage.usage.usage2)
        assertEquals(DirectionSplit(upload = 4010L, download = 6020L), usage.split2)
    }

    @Test
    fun `getAllAppUsage totals only count the filtered app`() = runTest {
        recordTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            start, end, UsageQuery(DataType.Mobile, dataUID = DataUIDService(1001)), UsageQuery(DataType.None)
        )!!

        assertEquals(3L, usage.totalUsage.usage.usage1)
        assertEquals(DirectionSplit(upload = 1L, download = 2L), usage.split1)
        assertEquals(0L, usage.totalUsage.usage.usage2)
        assertEquals(2, usage.appUsages.size)
    }

    @Test
    fun `getAllAppUsage applies each query's own app filter`() = runTest {
        recordTwoAppsPerTransport()

        val usage = networkUsageManager.getAllAppUsage(
            start,
            end,
            UsageQuery(DataType.Mobile, dataUID = DataUIDService(1001)),
            UsageQuery(DataType.Wifi, DataDirection.Download, DataUIDService(1002)),
        )!!

        assertEquals(3L, usage.totalUsage.usage.usage1)
        assertEquals(6000L, usage.totalUsage.usage.usage2)
        assertEquals(DirectionSplit(upload = 4000L, download = 6000L), usage.split2)
    }

    private fun recordTwoAppsPerTransport() {
        stats.record(DataType.Mobile, noon, upload = 1L, download = 2L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 400L, download = 600L, uid = 1002)
        stats.record(DataType.Wifi, noon, upload = 10L, download = 20L, uid = 1001)
        stats.record(DataType.Wifi, noon, upload = 4000L, download = 6000L, uid = 1002)
    }

    @Test
    fun `getAppUsageBreakdown splits one uid by type, direction and state`() = runTest {
        for ([type, scale] in listOf(DataType.Mobile to 1L, DataType.Wifi to 10L)) {
            stats.record(type, noon, upload = 1L * scale, download = 2L * scale, uid = 1001, state = DataState.Foreground)
            stats.record(type, noon, upload = 200L * scale, download = 400L * scale, uid = 1001)
            stats.record(type, noon, upload = 7000L, download = 7000L, uid = 1002, state = DataState.Foreground)
        }

        val breakdown = networkUsageManager.getAppUsageBreakdown(1001, start, end)!!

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
        for (type in listOf(DataType.Mobile, DataType.Wifi)) {
            stats.record(type, noon, upload = 7000L, download = 7000L, uid = 1001)
            stats.record(type, noon, upload = 30L, download = 50L, uid = null)
        }

        val breakdown = networkUsageManager.getAppUsageBreakdown(AppManager.UID_OTHER_USERS, start, end)!!

        assertEquals(false, breakdown.stateKnown)
        assertEquals(80L, breakdown.usage(DataType.Mobile))
        assertEquals(60L, breakdown.usage(direction = DataDirection.Upload))
        assertEquals(50L, breakdown.usage(DataType.Wifi, DataDirection.Download))
        assertEquals(0L, breakdown.usage(state = DataState.Foreground))
        assertEquals(0L, breakdown.usage(state = DataState.Background))
    }

    @Test
    fun `getAllAppUsage applies each query's own state filter`() = runTest {
        recordForegroundAndBackgroundUsage()

        val usage = networkUsageManager.getAllAppUsage(
            start,
            end,
            UsageQuery(DataType.Mobile, dataState = DataState.Foreground),
            UsageQuery(DataType.Mobile, dataState = DataState.Background),
        )!!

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
    fun `usage only known from the device total belongs to other users and has no state`() = runTest {
        recordForegroundAndBackgroundUsage()

        suspend fun usageByUid(state: DataState) =
            networkUsageManager.getNetworkDataForType(start, end, null, DataType.Mobile, state)!!
                .associate { it.uid to it.total }

        assertEquals(mapOf(1001 to 303L, 1002 to 30L, AppManager.UID_OTHER_USERS to 5000L), usageByUid(DataState.All))
        assertEquals(mapOf(1001 to 3L, 1002 to 30L), usageByUid(DataState.Foreground))
        assertEquals(mapOf(1001 to 300L), usageByUid(DataState.Background))
    }

    @Test
    fun `totalUsage combines state, direction and app filters`() = runTest {
        recordForegroundAndBackgroundUsage()

        val query = UsageQuery(DataType.Mobile, DataDirection.Download, DataUIDService(1001), DataState.Foreground)

        assertEquals(2L, networkUsageManager.totalUsage(query, start, end))
        assertEquals(200L, networkUsageManager.totalUsage(query.copy(dataState = DataState.Background), start, end))
        assertEquals(202L, networkUsageManager.totalUsage(query.copy(dataState = DataState.All), start, end))
    }

    private fun recordForegroundAndBackgroundUsage() {
        stats.record(DataType.Mobile, noon, upload = 1L, download = 2L, uid = 1001, state = DataState.Foreground)
        stats.record(DataType.Mobile, noon, upload = 100L, download = 200L, uid = 1001)
        stats.record(DataType.Mobile, noon, upload = 10L, download = 20L, uid = 1002, state = DataState.Foreground)
        stats.record(DataType.Mobile, noon, upload = 2000L, download = 3000L, uid = null)
    }

    @Test
    fun `daysUsage returns one value per day`() = runTest {
        stats.record(DataType.Mobile, noon, upload = 500L, download = 500L)
        stats.record(DataType.Mobile, noon.plusDays(2), upload = 100L, download = 200L)

        val result = networkUsageManager.daysUsage(day, day.plusDays(3), UsageQuery(DataType.Mobile))!!

        assertEquals(listOf(1000L, 0L, 300L), result.map { it.y1 })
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
    fun `periodUsage counts both series within the period only`() = runTest {
        val week = networkUsageManager.weekPeriods(LocalDate.of(2023, 10, 2), LocalDate.of(2023, 10, 3))[0]
        for ([type, bytes] in listOf(DataType.Mobile to 500L, DataType.Wifi to 50L)) {
            stats.record(type, week.start, upload = bytes)
            stats.record(type, week.end.minusHours(1), download = bytes)
            stats.record(type, week.start.minusHours(1), upload = 9000L)
            stats.record(type, week.end, upload = 9000L)
        }

        val value = networkUsageManager.periodUsage(week, UsageQuery(DataType.Mobile), UsageQuery(DataType.Wifi))!!

        assertEquals(1000L, value.y1)
        assertEquals(100L, value.y2)
    }

    @Test
    fun `periodUsage leaves missing series at zero`() = runTest {
        val period = networkUsageManager.dayPeriods(LocalDate.of(2023, 10, 1), LocalDate.of(2023, 10, 2))[0]

        val value = networkUsageManager.periodUsage(period, usageQuery1 = null, usageQuery2 = null)!!

        assertEquals(0L, value.y1)
        assertEquals(0L, value.y2)
    }
}
