package com.leekleak.trafficlight.ui.datausage

import com.leekleak.core.util.localNow
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.NetworkUsageManager
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val DATA_USAGE_DAILY_ROWS = 30
const val DATA_USAGE_HISTORY_DAYS = DATA_USAGE_DAILY_ROWS
const val DATA_USAGE_LAST_7_DAYS = 7
const val DATA_USAGE_LAST_30_DAYS = 30

data class DailyDataUsage(
    val date: LocalDate,
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = mobileBytes + wifiBytes
}

data class UsageTotals(
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = mobileBytes + wifiBytes

    val isEmpty: Boolean
        get() = mobileBytes == 0L && wifiBytes == 0L
}

data class DataUsageSummary(
    val today: LocalDate,
    val daily: List<DailyDataUsage>,
    val last7Days: UsageTotals,
    val last30Days: UsageTotals,
    val thisMonth: UsageTotals,
) {
    val isEmpty: Boolean
        get() = daily.all { it.totalBytes == 0L } &&
            last7Days.isEmpty &&
            last30Days.isEmpty &&
            thisMonth.isEmpty
}

fun millisUntilNextLocalDay(
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    val nextDayStart = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone)
    return Duration.between(now, nextDayStart.toInstant()).toMillis().coerceAtLeast(1000L)
}

class DataUsageLogic(
    private val networkUsageManager: NetworkUsageManager,
    private val clock: Clock = Clock.systemUTC(),
) {
    suspend fun loadSummary(): DataUsageSummary? {
        val today = clock.localNow().toLocalDate()
        val dailyStart = today.minusDays((DATA_USAGE_DAILY_ROWS - 1).toLong())
        val end = today.plusDays(1)

        // Each day is queried once over a disjoint half-open local-day range, so adjacent days
        // never double-count traffic. Mobile and Wi-Fi use separate transports and are summed.
        val days = networkUsageManager.daysUsage(
            startDate = dailyStart,
            endDate = end,
            usageQuery1 = UsageQuery(DataType.Mobile),
            usageQuery2 = UsageQuery(DataType.Wifi),
        ) ?: return null

        val daily = days.mapIndexed { index, usage ->
            DailyDataUsage(
                date = dailyStart.plusDays(index.toLong()),
                mobileBytes = usage.y1,
                wifiBytes = usage.y2,
            )
        }.asReversed()

        // Rolling and monthly summaries are queried independently over their exact local-day
        // ranges. This keeps them correct even when This Month reaches before the 30 daily rows.
        val last7Days = loadPeriod(today.minusDays((DATA_USAGE_LAST_7_DAYS - 1).toLong()), today)
            ?: return null
        val last30Days = loadPeriod(today.minusDays((DATA_USAGE_LAST_30_DAYS - 1).toLong()), today)
            ?: return null
        val thisMonth = loadPeriod(today.withDayOfMonth(1), today)
            ?: return null

        return DataUsageSummary(
            today = today,
            daily = daily,
            last7Days = last7Days,
            last30Days = last30Days,
            thisMonth = thisMonth,
        )
    }

    private suspend fun loadPeriod(start: LocalDate, endInclusive: LocalDate): UsageTotals? =
        coroutineScope {
            val startStamp = start.toTimestamp()
            val endStamp = endInclusive.plusDays(1).toTimestamp()
            val mobile = async {
                networkUsageManager.totalUsage(
                    UsageQuery(DataType.Mobile),
                    startStamp,
                    endStamp,
                )
            }
            val wifi = async {
                networkUsageManager.totalUsage(
                    UsageQuery(DataType.Wifi),
                    startStamp,
                    endStamp,
                )
            }
            val mobileBytes = mobile.await() ?: return@coroutineScope null
            val wifiBytes = wifi.await() ?: return@coroutineScope null
            UsageTotals(mobileBytes = mobileBytes, wifiBytes = wifiBytes)
        }
}
