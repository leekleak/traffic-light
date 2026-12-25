package com.leekleak.trafficlight.model

import com.leekleak.core.ui.components.MiniCardState
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.charts.ActivityDay
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageQuery
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

class DataPlanLogic(val networkUsageManager: NetworkUsageManager) {

    private suspend fun getFilteredUsage(dataPlan: DataPlan, startStamp: Long, endStamp: Long): Long? {
        val subscriber = dataPlan.subscriber ?: return null
        return networkUsageManager
            .getNetworkDataForType(startStamp, endStamp, subscriber.id, DataType.Mobile)
            ?.filter { usage -> usage.uid?.let { it in dataPlan.excludedApps } != true }
            ?.sumOf { it.total }
    }

    fun getDataSafety(dataPlan: DataPlan, snapshot: DataPlanSnapshot): MiniCardState {
        val totalMax = dataPlan.mainDataSize.byteValue
        if (totalMax <= 0L) return MiniCardState.NEUTRAL

        val usageRatio = snapshot.mainDataUsed.toDouble() / totalMax.toDouble()
        val startDate = dataPlan.getStartDate()
        val endDate = dataPlan.getStartDate(next = true)
        val timeRatio = Duration.between(startDate, LocalDateTime.now()).seconds.toDouble() / Duration.between(startDate, endDate).seconds.toDouble()
        val difference = if (usageRatio.isNaN()) 0.0 else usageRatio - timeRatio

        return when {
            (usageRatio > 0.95) -> MiniCardState.NEGATIVE
            (difference <= 0.0 || usageRatio < 0.1) -> MiniCardState.POSITIVE
            (difference <= 0.1) -> MiniCardState.NEUTRAL
            else -> MiniCardState.NEGATIVE
        }
    }

    suspend fun getTrend(dataPlan: DataPlan): Int? {
        val nowStamp = LocalDateTime.now().toTimestamp()
        val dayUsage = getFilteredUsage(dataPlan, nowStamp - 24 * 3_600_000, nowStamp) ?: return null
        val weekUsage = getFilteredUsage(
            dataPlan,
            nowStamp - 168 * 3_600_000,
            nowStamp - 24 * 3_600_000,
        ) ?: return null
        val hourAverage24 = dayUsage / 24.0
        val weekAverage = weekUsage / 144.0

        return ((hourAverage24 / max(weekAverage, 1.0) - 1) * 100.0).roundToInt()
    }

    suspend fun getBudget(
        dataPlan: DataPlan,
        snapshot: DataPlanSnapshot,
        lookbackDays: Int = 0,
        now: LocalDateTime = LocalDateTime.now(),
    ): PlanBudget? = coroutineScope {
        val usedByDate = BudgetCalculator.dayWindows(dataPlan, now, lookbackDays)
            .map { window ->
                async {
                    window.date to getFilteredUsage(dataPlan, window.start.toTimestamp(), window.end.toTimestamp())
                }
            }
            .awaitAll()
            .associate { [date, usage] -> date to (usage ?: return@coroutineScope null) }
        BudgetCalculator.compute(dataPlan, snapshot, usedByDate, now)
    }

    suspend fun getActivityUsage(
        dataPlan: DataPlan,
        maxDays: Int = 90,
        today: LocalDate = LocalDate.now(),
    ): List<ActivityDay>? = coroutineScope {
        val subscriber = dataPlan.subscriber ?: return@coroutineScope null
        val earliest = today.minusDays(maxDays - 1L)

        val periodStart = dataPlan.getStartDate().toLocalDate()
        val periodEnd = dataPlan.getStartDate(next = true).toLocalDate()
        val periodDays = ChronoUnit.DAYS.between(periodStart, periodEnd).coerceAtLeast(1)

        val hasConfiguredBudget = dataPlan.configured && dataPlan.mainDataSize.byteValue > 0L

        val days = (ChronoUnit.DAYS.between(earliest, today).toInt() + 1).coerceAtLeast(1)
        val excludedApps = dataPlan.excludedApps.toSet()

        val usages = (0 until days).map { offset ->
            async {
                val date = earliest.plusDays(offset.toLong())
                networkUsageManager.totalDayUsage(
                    query = UsageQuery(dataType = DataType.Mobile),
                    startDate = date,
                    subscriberId = subscriber.id,
                    endDate = date.plusDays(1),
                    excludedApps = excludedApps,
                )
            }
        }.awaitAll().map { it ?: return@coroutineScope null }

        val nominalDailyBudget = if (hasConfiguredBudget) {
            dataPlan.mainDataSize.byteValue / periodDays
        } else {
            percentileBudget(usages)
        }

        usages.mapIndexed { index, usage ->
            ActivityDay(
                date = earliest.plusDays(index.toLong()),
                usage = usage,
                nominalDailyBudget = nominalDailyBudget,
            )
        }
    }

    private fun percentileBudget(usages: List<Long>): Long {
        if (usages.isEmpty()) return 0L
        val sorted = usages.sortedDescending()
        val topCount = ((sorted.size + 9) / 10).coerceAtLeast(1)
        val threshold = sorted[(topCount - 1).coerceAtMost(sorted.lastIndex)]
        return if (threshold > 0L) threshold else sorted.first()
    }

    suspend fun getTopAppUsage(dataPlan: DataPlan): List<AppUsage>? {
        val subscriber = dataPlan.subscriber ?: return null
        val todayUsage = networkUsageManager.getAllAppUsage(
            startStamp = dataPlan.getStartDate().toTimestamp(),
            endStamp = LocalDate.now().plusDays(1).toTimestamp(),
            query1 = UsageQuery(DataType.Mobile),
            query2 = UsageQuery(DataType.None),
            subscriberId = subscriber.id
        ) ?: return null
        return todayUsage.appUsages
            .filter { it.app.uid !in dataPlan.excludedApps }
            .take(3)
    }
}