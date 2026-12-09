package com.leekleak.trafficlight.ui.history

import android.content.Intent
import android.provider.Settings
import androidx.annotation.IntRange
import androidx.appstate.transform.transform
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.BuildConfig
import com.leekleak.trafficlight.charts.StreamingBarSource
import com.leekleak.trafficlight.charts.model.BarValue
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.charts.model.ScrollableBarSource
import com.leekleak.trafficlight.charts.model.StaticBarSource
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.HistoryPreferenceRepo
import com.leekleak.trafficlight.database.HourUsage
import com.leekleak.trafficlight.database.TimespanUsage
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.AppManager.Companion.removedApp
import com.leekleak.trafficlight.model.AppManager.Companion.tetheringApp
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.NetworkUsageManager
import com.leekleak.trafficlight.model.PermissionManager
import com.leekleak.trafficlight.model.UsagePeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

const val MAX_DAYS = 90
const val MAX_WEEKS = 16
const val MAX_MONTHS = 4

private data class HistoryInputs(
    val query1: UsageQuery = UsageQuery(DataType.Mobile),
    val query2: UsageQuery = UsageQuery(DataType.Wifi),
    val dateParams: DateParams = DateParams(LocalDate.now(), Timespan.Day),
    val selectedHour: Int = 22,
)

private class BarGeneration(
    val periods: List<UsagePeriod>,
    val source: StreamingBarSource,
) {
    fun valuesFor(newPeriods: List<UsagePeriod>): Map<Int, BarValue> {
        val byBounds = source.displayedValues().mapKeys { [i, _] -> periods[i].start to periods[i].end }
        return buildMap {
            newPeriods.forEachIndexed { i, period ->
                byBounds[period.start to period.end]?.let { put(i, it) }
            }
        }
    }
}

data class HistoryUiState(
    val barSource: ScrollableBarSource = StaticBarSource(List(MAX_DAYS) { ScrollableBarData() }),
    val query1: UsageQuery = UsageQuery(DataType.Mobile),
    val query2: UsageQuery = UsageQuery(DataType.Wifi),
    val dateParams: DateParams = DateParams(LocalDate.now(), Timespan.Day),
    val selectedHour: Int = 22,
    val filtersChanged: Boolean = false,
    val timespanUsage: TimespanUsage = TimespanUsage(),
    val appDirectory: List<DataUID> = emptyList(),
    val hourList: List<HourUsage> = emptyList(),
    val shizukuPermissionGranted: Boolean = false,
    val shizukuRunning: Boolean = false,
    val timespanStartDate: LocalDate = LocalDate.now().plusDays(1).minusDays(MAX_DAYS.toLong()),
) {
    val queries: Pair<UsageQuery, UsageQuery>
        get() = query1 to query2

    val appFilterActive: Boolean
        get() = query1.dataUID.uidQuery != null || query2.dataUID.uidQuery != null

    val showShizukuNotRunning: Boolean
        get() = BuildConfig.SHIZUKU && shizukuPermissionGranted && !shizukuRunning
}

class HistoryVM(
    private val networkUsageManager: NetworkUsageManager,
    private val appManager: AppManager,
    private val prefs: HistoryPreferenceRepo,
    private val permissionManager: PermissionManager,
): ViewModel() {
    private val refreshTrigger = MutableStateFlow(0)
    private val inputs = MutableStateFlow(HistoryInputs())
    private var previousBars: BarGeneration? = null

    val uiState: State<HistoryUiState> = transform(
        initialValue = HistoryUiState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val current by inputs.collectAsState(HistoryInputs())
        val query1 = current.query1
        val query2 = current.query2
        val dateParams = current.dateParams
        val selectedHour = current.selectedHour
        val appFiltered = query1.dataUID.uidQuery != null || query2.dataUID.uidQuery != null
        val refresh by refreshTrigger.collectAsState()

        val savedQuery1 by prefs.query1.collectAsState(UsageQuery(DataType.Mobile))
        val savedQuery2 by prefs.query2.collectAsState(UsageQuery(DataType.Wifi))
        val savedTimespan by prefs.timespan.collectAsState(Timespan.Day)

        val shizukuPermissionGranted by permissionManager.shizukuPermissionGranted.collectAsState()
        val shizukuRunning by permissionManager.shizukuRunning.collectAsState()

        val barTimespan = if (dateParams.timespan == Timespan.Hour) Timespan.Day else dateParams.timespan
        val bars = remember(refresh, query1, query2, barTimespan) {
            val [startDate, endDate] = getDatesForTimespan(barTimespan)
            val periods = when (barTimespan) {
                Timespan.Week -> networkUsageManager.weekPeriods(startDate, endDate)
                Timespan.Month -> networkUsageManager.monthPeriods(startDate, endDate)
                else -> networkUsageManager.dayPeriods(startDate, endDate)
            }
            val source = StreamingBarSource(
                metas = periods.map { it.meta },
                placeholders = previousBars?.valuesFor(periods).orEmpty(),
            ) { i ->
                networkUsageManager.periodUsage(periods[i], query1, query2)
            }
            BarGeneration(periods, source)
        }
        SideEffect { previousBars = bars }
        LaunchedEffect(bars) { bars.source.run() }
        val barSource = bars.source

        val timespanUsage: TimespanUsage = if (appFiltered) {
            TimespanUsage()
        } else {
            val list by produceState(
                initialValue = TimespanUsage(),
                refresh, dateParams, query1, query2, selectedHour
            ) {
                value = if (dateParams.timespan == Timespan.Hour) {
                    val spanStart = dateParams.day.atTime(selectedHour, 0)
                    networkUsageManager.getAllAppUsage(
                        startStamp = spanStart.toTimestamp(),
                        endStamp = spanStart.plusHours(2).toTimestamp(),
                        query1 = query1,
                        query2 = query2,
                    )
                } else {
                    val [startDate, endDate] = dateParams.getStartEndDates()
                    networkUsageManager.getAllAppUsage(
                        startStamp = startDate.atStartOfDay().toTimestamp(),
                        endStamp = endDate.atStartOfDay().toTimestamp(),
                        query1 = query1,
                        query2 = query2,
                    )
                }
            }
            list
        }

        val hourList: List<HourUsage> = if (dateParams.timespan == Timespan.Hour) {
            val list by produceState(emptyList(), refresh, dateParams, query1, query2) {
                value = networkUsageManager.getAllHourUsage(dateParams, query1, query2)
            }
            list
        } else {
            emptyList()
        }

        val appDirectory by produceState(initialValue = emptyList(), refresh) {
            value = listOf(allApp, tetheringApp, removedApp).plus(appManager.getAllApps())
        }

        HistoryUiState(
            barSource = barSource,
            query1 = query1,
            query2 = query2,
            dateParams = dateParams,
            selectedHour = selectedHour,
            filtersChanged = (query1 != savedQuery1) ||
                (query2 != savedQuery2) ||
                (dateParams.timespan != savedTimespan),
            timespanUsage = timespanUsage,
            appDirectory = appDirectory,
            hourList = hourList,
            shizukuPermissionGranted = shizukuPermissionGranted,
            shizukuRunning = shizukuRunning,
            timespanStartDate = getDatesForTimespan(dateParams.timespan).first,
        )
    }

    init {
        viewModelScope.launch {
            val savedQuery1 = prefs.query1.first()
            val savedQuery2 = prefs.query2.first()
            val savedTimespan = prefs.timespan.first()
            inputs.update {
                it.copy(
                    query1 = savedQuery1,
                    query2 = savedQuery2,
                    dateParams = it.dateParams.copy(timespan = savedTimespan),
                )
            }
        }
    }

    fun refresh() {
        refreshTrigger.value += 1
        inputs.update {
            it.copy(dateParams = it.dateParams.copy(day = LocalDate.now()))
        }
    }

    fun getDatesForTimespan(timespan: Timespan = Timespan.Day): Pair<LocalDate, LocalDate> {
        val now = LocalDate.now().plusDays(1)
        return when (timespan) {
            Timespan.Day, Timespan.Hour -> now.minusDays(MAX_DAYS.toLong()) to now
            Timespan.Week -> {
                val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
                now.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
                    .minusWeeks((MAX_WEEKS - 1).toLong()) to now
            }
            Timespan.Month -> now.withDayOfMonth(1).minusMonths((MAX_MONTHS - 1).toLong()) to now
        }
    }

    fun updateQuery(@IntRange(1, 2) n: Int, newQuery: UsageQuery) {
        inputs.update {
            when (n) {
                1 -> it.copy(query1 = newQuery)
                2 -> it.copy(query2 = newQuery)
                else -> throw IllegalArgumentException("Invalid query index: $n")
            }
        }
    }
    
    fun updateQueries(query1: UsageQuery, query2: UsageQuery) {
        inputs.update { it.copy(query1 = query1, query2 = query2) }
    }

    fun updateQueryUID(@IntRange(1, 2) n: Int, uid: Int) {
        viewModelScope.launch {
            val dataUID = appManager.getAppForUID(uid)
            inputs.update {
                when (n) {
                    1 -> it.copy(query1 = it.query1.copy(dataUID = dataUID))
                    2 -> it.copy(query2 = it.query2.copy(dataUID = dataUID))
                    else -> throw IllegalArgumentException("Invalid query index: $n")
                }
            }
        }
    }

    fun updateDateQuery(
        day: LocalDate = inputs.value.dateParams.day,
        timespan: Timespan = inputs.value.dateParams.timespan,
    ) {
        inputs.update { it.copy(dateParams = DateParams(day, timespan)) }
    }

    fun updateHourQuery(hour: Int) {
        inputs.update { it.copy(selectedHour = hour) }
    }

    fun persistFilters() {
        val current = inputs.value
        viewModelScope.launch { prefs.saveQuery(1, current.query1) }
        viewModelScope.launch { prefs.saveQuery(2, current.query2) }
        viewModelScope.launch { prefs.saveTimespan(current.dateParams.timespan) }
    }

    fun resetFilters() = viewModelScope.launch {
        val savedQuery1 = prefs.query1.first()
        val savedQuery2 = prefs.query2.first()
        val savedTimespan = prefs.timespan.first()
        inputs.update {
            it.copy(
                query1 = savedQuery1,
                query2 = savedQuery2,
                dateParams = it.dateParams.copy(timespan = savedTimespan),
            )
        }
    }

    suspend fun packageSettingsIntent(uid: Int): Intent? {
        val app = appManager.getAppForUID(uid)
        if (app.packageName.isEmpty()) return null
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${app.packageName}".toUri()
        )
    }
}

enum class Timespan { Day, Week, Month, Hour }

data class DateParams(val day: LocalDate, val timespan: Timespan = Timespan.Day) {
    fun getStartEndDates(): Pair<LocalDate, LocalDate> {
        return when (timespan) {
            Timespan.Day, Timespan.Hour -> Pair(day, day.plusDays(1))
            Timespan.Week -> {
                val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
                val start = day.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
                Pair(start, start.plusDays(7))
            }
            Timespan.Month -> {
                val start = day.withDayOfMonth(1)
                Pair(start, start.plusMonths(1))
            }
        }
    }
}
