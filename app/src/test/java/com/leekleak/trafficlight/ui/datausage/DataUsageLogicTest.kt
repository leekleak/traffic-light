package com.leekleak.trafficlight.ui.datausage

import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.testing.FakeNetworkStats
import com.leekleak.trafficlight.testing.FakeNetworkStats.Denial
import com.leekleak.trafficlight.testing.TestClock
import com.leekleak.trafficlight.testing.UtcRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataUsageLogicTest {
    @get:Rule val utc = UtcRule()

    private val stats = FakeNetworkStats()
    private val clock = TestClock(LocalDateTime.of(2026, 12, 31, 12, 0))
    private val logic = DataUsageLogic(stats.networkUsageManager, clock)

    @Test
    fun `always returns exactly 30 daily rows newest first including empty days`() = runTest {
        val today = LocalDate.of(2026, 12, 31)
        stats.record(DataType.Mobile, today.atTime(10, 0), upload = 100L, download = 200L)
        stats.record(DataType.Wifi, today.atTime(10, 0), upload = 1000L, download = 2000L)
        stats.record(DataType.Wifi, today.minusDays(2).atTime(9, 0), download = 500L)

        val summary = logic.loadSummary()!!

        assertEquals(DATA_USAGE_DAILY_ROWS, summary.daily.size)
        assertEquals(today, summary.daily.first().date)
        assertEquals(today.minusDays(29), summary.daily.last().date)
        assertEquals(
            (0 until 30).map { today.minusDays(it.toLong()) },
            summary.daily.map { it.date },
        )

        val todayUsage = summary.daily.first()
        assertEquals(300L, todayUsage.mobileBytes)
        assertEquals(3000L, todayUsage.wifiBytes)
        assertEquals(3300L, todayUsage.totalBytes)

        val yesterday = summary.daily[1]
        assertEquals(0L, yesterday.mobileBytes)
        assertEquals(0L, yesterday.wifiBytes)
        assertEquals(0L, yesterday.totalBytes)

        val twoDaysAgo = summary.daily[2]
        assertEquals(500L, twoDaysAgo.wifiBytes)
    }

    @Test
    fun `last 7 days includes today and previous 6 calendar days only`() = runTest {
        val today = LocalDate.of(2026, 12, 31)
        stats.record(DataType.Wifi, today.atTime(10, 0), download = 100L)
        stats.record(DataType.Mobile, today.minusDays(6).atTime(10, 0), download = 200L)
        stats.record(DataType.Wifi, today.minusDays(7).atTime(10, 0), download = 9000L)
        stats.record(DataType.Mobile, today.minusDays(20).atTime(10, 0), download = 5000L)

        val summary = logic.loadSummary()!!

        assertEquals(UsageTotals(mobileBytes = 200L, wifiBytes = 100L), summary.last7Days)
        assertEquals(300L, summary.last7Days.totalBytes)
        assertEquals(
            UsageTotals(mobileBytes = 5200L, wifiBytes = 9100L),
            summary.last30Days,
        )
    }

    @Test
    fun `last 30 days includes today and previous 29 calendar days only`() = runTest {
        val today = LocalDate.of(2026, 12, 31)
        stats.record(DataType.Wifi, today.minusDays(29).atTime(10, 0), download = 300L)
        stats.record(DataType.Mobile, today.atTime(10, 0), download = 100L)
        stats.record(DataType.Wifi, today.minusDays(30).atTime(10, 0), download = 9000L)

        val summary = logic.loadSummary()!!

        assertEquals(UsageTotals(mobileBytes = 100L, wifiBytes = 300L), summary.last30Days)
        assertEquals(400L, summary.last30Days.totalBytes)
        assertEquals(today.minusDays(29), summary.daily.last().date)
    }

    @Test
    fun `this month starts on first calendar day and is independent of last 30 days`() = runTest {
        val today = LocalDate.of(2026, 12, 31)
        stats.record(DataType.Wifi, LocalDateTime.of(2026, 11, 30, 10, 0), download = 9000L)
        stats.record(DataType.Mobile, LocalDateTime.of(2026, 12, 1, 10, 0), upload = 100L)
        stats.record(DataType.Wifi, LocalDateTime.of(2026, 12, 15, 10, 0), download = 200L)
        stats.record(DataType.Mobile, today.atTime(8, 0), download = 300L)
        stats.record(DataType.Wifi, today.atTime(9, 0), upload = 400L)

        val summary = logic.loadSummary()!!

        // Dec 1 is outside the rolling last 30 days (Dec 2..Dec 31) but inside This Month.
        assertEquals(UsageTotals(mobileBytes = 400L, wifiBytes = 600L), summary.thisMonth)
        assertEquals(1000L, summary.thisMonth.totalBytes)
        assertEquals(UsageTotals(mobileBytes = 300L, wifiBytes = 600L), summary.last30Days)
        assertEquals(UsageTotals(mobileBytes = 300L, wifiBytes = 400L), summary.last7Days)
    }

    @Test
    fun `handles month and year transitions`() = runTest {
        val newClock = TestClock(LocalDateTime.of(2027, 1, 1, 0, 30))
        val newLogic = DataUsageLogic(stats.networkUsageManager, newClock)

        stats.record(DataType.Wifi, LocalDateTime.of(2026, 12, 2, 12, 0), download = 1600L)
        stats.record(DataType.Mobile, LocalDateTime.of(2026, 12, 3, 12, 0), download = 800L)
        stats.record(DataType.Wifi, LocalDateTime.of(2026, 12, 25, 12, 0), download = 400L)
        stats.record(DataType.Mobile, LocalDateTime.of(2026, 12, 31, 23, 0), download = 100L)
        stats.record(DataType.Wifi, LocalDateTime.of(2027, 1, 1, 0, 0), download = 200L)

        val summary = newLogic.loadSummary()!!

        assertEquals(LocalDate.of(2027, 1, 1), summary.today)
        assertEquals(30, summary.daily.size)
        assertEquals(LocalDate.of(2027, 1, 1), summary.daily.first().date)
        assertEquals(LocalDate.of(2026, 12, 31), summary.daily[1].date)
        assertEquals(LocalDate.of(2026, 12, 3), summary.daily.last().date)
        assertEquals(200L, summary.daily.first().wifiBytes)
        assertEquals(100L, summary.daily[1].mobileBytes)

        // Last 7 Days: Dec 26..Jan 1.
        assertEquals(UsageTotals(mobileBytes = 100L, wifiBytes = 200L), summary.last7Days)
        // Last 30 Days: Dec 3..Jan 1.
        assertEquals(UsageTotals(mobileBytes = 900L, wifiBytes = 600L), summary.last30Days)
        // This Month: Jan 1 only.
        assertEquals(UsageTotals(mobileBytes = 0L, wifiBytes = 200L), summary.thisMonth)
        assertFalse(summary.isEmpty)
    }

    @Test
    fun `summary reports empty when no traffic was recorded`() = runTest {
        val summary = logic.loadSummary()!!

        assertEquals(30, summary.daily.size)
        assertTrue(summary.isEmpty)
        assertTrue(summary.last7Days.isEmpty)
        assertTrue(summary.last30Days.isEmpty)
        assertTrue(summary.thisMonth.isEmpty)
        assertEquals(0L, summary.thisMonth.totalBytes)
    }

    @Test
    fun `summary is not empty when only usage before last 30 days exists`() = runTest {
        val today = LocalDate.of(2026, 12, 31)
        // Dec 1 is inside This Month but outside the displayed 30 daily rows / Last 30 Days.
        stats.record(DataType.Mobile, LocalDateTime.of(2026, 12, 1, 10, 0), download = 1L)

        val summary = logic.loadSummary()!!

        assertTrue(summary.daily.all { it.totalBytes == 0L })
        assertTrue(summary.last7Days.isEmpty)
        assertTrue(summary.last30Days.isEmpty)
        assertFalse(summary.thisMonth.isEmpty)
        assertFalse(summary.isEmpty)
    }

    @Test
    fun `summary is not empty when any day has traffic`() = runTest {
        stats.record(DataType.Mobile, clock.now, download = 1L)

        assertFalse(logic.loadSummary()!!.isEmpty)
    }

    @Test
    fun `summary is null when usage access is denied`() = runTest {
        stats.record(DataType.Wifi, clock.now, download = 1000L)

        for (denial in Denial.entries - Denial.None) {
            stats.denial = denial
            assertNull(denial.name, logic.loadSummary())
        }
    }

    @Test
    fun `daily and summary boundaries follow local timezone`() = runTest {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+02:00"))
            val localStats = FakeNetworkStats()
            val localClock = TestClock(LocalDateTime.of(2026, 12, 31, 12, 0))
            val localLogic = DataUsageLogic(localStats.networkUsageManager, localClock)
            val today = LocalDate.of(2026, 12, 31)

            localStats.record(DataType.Mobile, today.atTime(0, 0), download = 100L)
            localStats.record(DataType.Wifi, today.minusDays(1).atTime(23, 0), download = 200L)

            val summary = localLogic.loadSummary()!!

            assertEquals(100L, summary.daily[0].mobileBytes)
            assertEquals(0L, summary.daily[0].wifiBytes)
            assertEquals(0L, summary.daily[1].mobileBytes)
            assertEquals(200L, summary.daily[1].wifiBytes)
            assertEquals(UsageTotals(mobileBytes = 100L, wifiBytes = 200L), summary.last7Days)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `next local day delay handles calendar date boundary`() {
        val instant = LocalDateTime.of(2026, 12, 31, 23, 59, 30)
            .atZone(ZoneId.of("UTC"))
            .toInstant()

        assertEquals(30_000L, millisUntilNextLocalDay(instant, ZoneId.of("UTC")))
    }

    @Test
    fun `zero usage is displayed as 0 MB`() {
        assertEquals("0 MB", formatDataUsageSize(0L, metric = false))
        assertEquals("0 MB", formatDataUsageSize(0L, metric = true))
    }

    @Test
    fun `size values use the selected metric base`() {
        val oneGiB = 1024L * 1024L * 1024L

        assertEquals("1.0 GB", formatDataUsageSize(oneGiB, metric = false))
        assertEquals("1.5 GB", formatDataUsageSize(1_500_000_000L, metric = true))
        assertEquals("1.0 MB", formatDataUsageSize(1024L * 1024L, metric = false))
    }

    @Test
    fun `dates show today and readable previous dates`() {
        val today = LocalDate.of(2026, 12, 31)

        assertEquals("Today", formatDataUsageDate(today, today, "Today", Locale.US))
        assertEquals(
            "Dec 30, 2026",
            formatDataUsageDate(LocalDate.of(2026, 12, 30), today, "Today", Locale.US),
        )
    }
}
