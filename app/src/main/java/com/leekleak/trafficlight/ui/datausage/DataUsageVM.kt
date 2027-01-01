package com.leekleak.trafficlight.ui.datausage

import android.app.Activity
import androidx.appstate.transform.transform
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.trafficlight.model.NetworkUsageManager
import com.leekleak.trafficlight.model.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DataUsageUiState(
    val loading: Boolean = true,
    val permissionGranted: Boolean = true,
    val error: Boolean = false,
    val dailyUsage: List<DailyDataUsage> = emptyList(),
    val today: LocalDate? = null,
    val last7Days: UsageTotals = UsageTotals(),
    val last30Days: UsageTotals = UsageTotals(),
    val thisMonth: UsageTotals = UsageTotals(),
) {
    val isEmpty: Boolean
        get() = !loading && !error && permissionGranted &&
            dailyUsage.all { it.totalBytes == 0L } &&
            last7Days.isEmpty &&
            last30Days.isEmpty &&
            thisMonth.isEmpty
}

private sealed interface DataUsageLoadResult {
    data object PermissionRequired : DataUsageLoadResult
    data object Error : DataUsageLoadResult
    data class Success(val summary: DataUsageSummary) : DataUsageLoadResult
}

class DataUsageVM(
    networkUsageManager: NetworkUsageManager,
    private val permissionManager: PermissionManager,
) : ViewModel() {
    private val logic = DataUsageLogic(networkUsageManager)
    private val refreshTrigger = MutableStateFlow(0)

    init {
        // Recalculate when the local calendar day changes while the screen stays open.
        viewModelScope.launch {
            while (isActive) {
                delay(millisUntilNextLocalDay())
                refresh()
            }
        }
    }

    val uiState: State<DataUsageUiState> = transform(
        initialValue = DataUsageUiState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val refresh by refreshTrigger.collectAsState()
        val permissionGranted by permissionManager.usagePermission.collectAsState()

        val result by produceState<DataUsageLoadResult?>(null, refresh, permissionGranted) {
            if (!permissionGranted) {
                value = DataUsageLoadResult.PermissionRequired
                return@produceState
            }
            // Keep the previous result visible while refreshing to avoid a loading flash,
            // matching Overview/History behavior.
            value = logic.loadSummary()
                ?.let(DataUsageLoadResult::Success)
                ?: DataUsageLoadResult.Error
        }

        val summary = (result as? DataUsageLoadResult.Success)?.summary
        DataUsageUiState(
            loading = permissionGranted && (result == null || result == DataUsageLoadResult.PermissionRequired),
            permissionGranted = permissionGranted,
            error = result == DataUsageLoadResult.Error,
            dailyUsage = summary?.daily.orEmpty(),
            today = summary?.today,
            last7Days = summary?.last7Days ?: UsageTotals(),
            last30Days = summary?.last30Days ?: UsageTotals(),
            thisMonth = summary?.thisMonth ?: UsageTotals(),
        )
    }

    fun refresh() {
        refreshTrigger.value += 1
    }

    fun askUsagePermission(activity: Activity?) {
        permissionManager.askUsagePermission(activity)
    }
}
