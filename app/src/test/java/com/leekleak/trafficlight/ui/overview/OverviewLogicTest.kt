package com.leekleak.trafficlight.ui.overview

import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.testing.FakeNetworkStats
import com.leekleak.trafficlight.testing.TestClock
import com.leekleak.trafficlight.testing.UtcRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverviewLogicTest {
    @get:Rule val utc = UtcRule()

    private val stats = FakeNetworkStats()
    private val clock = TestClock(LocalDateTime.of(2023, 6, 14, 13, 0))
    private val logic = OverviewLogic(stats.networkUsageManager, clock)
    private val query = UsageQuery(DataType.Wifi)

    @Test
    fun `month usage starts on the first and ignores other networks`() = runTest {
        stats.record(DataType.Wifi, LocalDateTime.of(2023, 5, 31, 23, 0), download = 5000L)
        stats.record(DataType.Wifi, LocalDateTime.of(2023, 6, 1, 0, 0), upload = 10L, download = 30L)
        stats.record(DataType.Wifi, clock.now, download = 2L)
        stats.record(DataType.Mobile, LocalDateTime.of(2023, 6, 5, 12, 0), download = 7000L)

        assertEquals(42L, logic.getUsage(query, OverviewRange.Month))
    }

    @Test
    fun `today graph has a point for every two hours so far`() = runTest {
        val today = LocalDate.of(2023, 6, 14)
        stats.record(DataType.Wifi, today.atTime(4, 0), upload = 10L, download = 20L)
        stats.record(DataType.Wifi, today.atTime(2, 0), upload = 1L, download = 2L)

        val graph = logic.getGraphUsage(query, OverviewRange.Today)!!

        assertEquals(listOf(0, 2, 4, 6, 8, 10, 12), graph.map { it.start.hour })
        assertEquals(listOf(0f, 3f, 30f, 0f, 0f, 0f, 0f), graph.map { it.value })
    }

    @Test
    fun `top apps count the same recent usage as the total`() = runTest {
        stats.record(DataType.Wifi, clock.now, download = 1000L)

        OverviewRange.entries.forEach { range ->
            assertEquals(1000L, logic.getUsage(query, range))
            assertEquals(1000L, logic.getTopAppUsage(query, range)!!.single().usage.usage1)
        }
    }

    @Test
    fun `highlight indices pick the highest non zero values respecting the gap`() {
        val values = listOf(0f, 50f, 10f, 90f, 80f, 0f)

        assertEquals(listOf(3, 1), highlightIndices(values, count = 2, minGap = 2))
    }

    @Test
    fun `highlight indices ignore zeros and cap the number of markers`() {
        val values = listOf(1f, 0f, 5f, 4f, 3f, 2f)

        assertEquals(listOf(2, 3, 4), highlightIndices(values, count = 3, minGap = 1))
    }

    @Test
    fun `top apps are the three biggest of the selected range`() = runTest {
        val june2 = LocalDateTime.of(2023, 6, 2, 12, 0)
        listOf(10 to 100L, 11 to 400L, 12 to 200L, 13 to 300L).forEach { [uid, bytes] ->
            stats.record(DataType.Wifi, june2, download = bytes, uid = uid)
        }
        stats.record(DataType.Wifi, LocalDateTime.of(2023, 5, 30, 12, 0), download = 9000L, uid = 10)

        val apps = logic.getTopAppUsage(query, OverviewRange.Month)!!

        assertEquals(listOf(11 to 400L, 13 to 300L, 12 to 200L), apps.map { it.app.uid to it.usage.usage1 })
    }
}
