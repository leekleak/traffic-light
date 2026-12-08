package com.leekleak.trafficlight.ui.history

import android.content.Intent
import android.provider.Settings
import androidx.annotation.IntRange
import androidx.appstate.transform.transform
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.BuildConfig
import com.leekleak.trafficlight.charts.model.ScrollableBarData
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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
    val listParam: ListParam = ListParam.AppList,
    val dateParams: DateParams = DateParams(LocalDate.now(), Timespan.Day),
    val selectedHour: Int = 22,
)

data class HistoryUiState(
    val usage: List<ScrollableBarData> = List(MAX_DAYS) { ScrollableBarData() },
    val query1: UsageQuery = UsageQuery(DataType.Mobile),
    val query2: UsageQuery = UsageQuery(DataType.Wifi),
    val listParam: ListParam = ListParam.AppList,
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

    val uiState: State<HistoryUiState> = transform(
        initialValue = HistoryUiState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val current by inputs.collectAsState(HistoryInputs())
        val query1 = current.query1
        val query2 = current.query2
        val listParam = current.listParam
        val dateParams = current.dateParams
        val selectedHour = current.selectedHour
        val appFiltered = query1.dataUID.uidQuery != null || query2.dataUID.uidQuery != null
        val refresh by refreshTrigger.collectAsState()

        val savedQuery1 by prefs.query1.collectAsState(UsageQuery(DataType.Mobile))
        val savedQuery2 by prefs.query2.collectAsState(UsageQuery(DataType.Wifi))
        val savedListParam by prefs.listParam.collectAsState(ListParam.AppList)

        val shizukuPermissionGranted by permissionManager.shizukuPermissionGranted.collectAsState()
        val shizukuRunning by permissionManager.shizukuRunning.collectAsState()

        val usage by produceState(
            initialValue = List(
                when (dateParams.timespan) {
                    Timespan.Day -> MAX_DAYS
                    Timespan.Week -> MAX_WEEKS
                    Timespan.Month -> MAX_MONTHS
                }
            ) { ScrollableBarData() },
            refresh, query1, query2, dateParams.timespan,
        ) {
            val [startDate, endDate] = getDatesForTimespan(dateParams.timespan)
            value = when (dateParams.timespan) {
                Timespan.Day -> networkUsageManager.daysUsage(
                    startDate = startDate,
                    endDate = endDate,
                    usageQuery1 = query1,
                    usageQuery2 = query2,
                )
                Timespan.Week -> networkUsageManager.weeksUsage(
                    startDate = startDate,
                    endDate = endDate,
                    usageQuery1 = query1,
                    usageQuery2 = query2,
                )
                Timespan.Month -> networkUsageManager.monthsUsage(
                    startDate = startDate,
                    endDate = endDate,
                    usageQuery1 = query1,
                    usageQuery2 = query2,
                )
            }.first()
        }

        val timespanUsage: TimespanUsage = if (appFiltered) {
            TimespanUsage()
        } else {
            val list by produceState(
                initialValue = TimespanUsage(),
                refresh, dateParams, query1, query2, listParam, selectedHour
            ) {
                value = if (listParam == ListParam.HourList) {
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

        val hourList: List<HourUsage> = if (listParam == ListParam.HourList) {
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
            usage = usage,
            query1 = query1,
            query2 = query2,
            listParam = listParam,
            dateParams = dateParams,
            selectedHour = selectedHour,
            filtersChanged = (query1 != savedQuery1) ||
                (query2 != savedQuery2) ||
                (listParam != savedListParam),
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
            val savedListParam = prefs.listParam.first()
            inputs.update {
                it.copy(
                    query1 = savedQuery1,
                    query2 = savedQuery2,
                    listParam = savedListParam,
                )
            }
        }
        inputs
            .map { it.listParam == ListParam.HourList }
            .distinctUntilChanged()
            .onEach { hourView ->
                if (hourView) {
                    inputs.update {
                        it.copy(dateParams = it.dateParams.copy(timespan = Timespan.Day))
                    }
                }
            }
            .launchIn(viewModelScope)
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
            Timespan.Day -> now.minusDays(MAX_DAYS.toLong()) to now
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
        inputs.update {
            val span = if (it.listParam == ListParam.HourList) Timespan.Day else timespan
            it.copy(dateParams = DateParams(day, span))
        }
    }

    fun updateHourQuery(hour: Int) {
        inputs.update { it.copy(selectedHour = hour) }
    }

    fun updateListQuery(newList: ListParam = inputs.value.listParam) {
        inputs.update { it.copy(listParam = newList) }
    }

    fun persistFilters() {
        val current = inputs.value
        viewModelScope.launch { prefs.saveQuery(1, current.query1) }
        viewModelScope.launch { prefs.saveQuery(2, current.query2) }
        viewModelScope.launch { prefs.saveListParam(current.listParam) }
    }

    fun resetFilters() = viewModelScope.launch {
        val savedQuery1 = prefs.query1.first()
        val savedQuery2 = prefs.query2.first()
        val savedListParam = prefs.listParam.first()
        inputs.update {
            it.copy(
                query1 = savedQuery1,
                query2 = savedQuery2,
                listParam = savedListParam,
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

enum class Timespan { Day, Week, Month }

data class DateParams(val day: LocalDate, val timespan: Timespan = Timespan.Day) {
    fun getStartEndDates(): Pair<LocalDate, LocalDate> {
        return when (timespan) {
            Timespan.Day -> Pair(day, day.plusDays(1))
            Timespan.Week -> {
                val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
                val start = day.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
                Pair(start, start.plusDays(7))
            }
            Timespan.Month -> {
                val start = day.withDayOfMonth(1)
                Pair(start, start.plusMonths(1).minusDays(1))
            }
        }
    }
}

enum class ListParam {
    AppList,
    HourList
}
