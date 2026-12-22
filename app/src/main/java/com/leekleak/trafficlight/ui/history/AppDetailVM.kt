package com.leekleak.trafficlight.ui.history

import android.content.Intent
import android.provider.Settings
import androidx.appstate.transform.transform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageBreakdown
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.DataUIDApp
import com.leekleak.trafficlight.model.NetworkUsageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

data class CustomQuery(
    val type: DataType = DataType.All,
    val direction: DataDirection = DataDirection.Bidirectional,
    val state: DataState = DataState.All,
) {
    companion object {
        fun from(primary: UsageQuery, secondary: UsageQuery): CustomQuery {
            val source = if (primary.dataType != DataType.None) primary else secondary
            val types = setOf(primary.dataType, secondary.dataType) - DataType.None
            return CustomQuery(
                type = types.singleOrNull() ?: DataType.All,
                direction = source.dataDirection,
                state = source.dataState,
            )
        }
    }
}

data class AppDetailUiState(
    val app: DataUID? = null,
    val breakdown: UsageBreakdown? = null,
    val customQuery: CustomQuery = CustomQuery(),
    val launchIntent: Intent? = null,
    val settingsIntent: Intent? = null,
) {
    val customUsage: Long?
        get() = breakdown?.usage(customQuery.type, customQuery.direction, customQuery.state)
}

private data class AppDetailTarget(
    val app: DataUID,
    val startStamp: Long,
    val endStamp: Long,
)

class AppDetailVM(
    private val networkUsageManager: NetworkUsageManager,
    private val appManager: AppManager,
) : ViewModel() {
    private val target = MutableStateFlow<AppDetailTarget?>(null)
    private val customQuery = MutableStateFlow(CustomQuery())

    val uiState: State<AppDetailUiState> = transform(
        initialValue = AppDetailUiState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val current by target.collectAsState()
        val query by customQuery.collectAsState()
        val app = current?.app

        val breakdown = loadFor(current) {
            networkUsageManager.getAppUsageBreakdown(it.app.uid, it.startStamp, it.endStamp)
        }
        val launchIntent = loadFor(current) {
            (it.app as? DataUIDApp)?.let { app -> appManager.getLaunchIntent(app.packageName) }
        }
        val settingsIntent = remember(app) {
            (app as? DataUIDApp)?.let {
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${it.packageName}".toUri()
                )
            }
        }

        AppDetailUiState(
            app = app,
            breakdown = breakdown,
            customQuery = query,
            launchIntent = launchIntent,
            settingsIntent = settingsIntent,
        )
    }

    fun open(app: DataUID, dateParams: DateParams, primary: UsageQuery, secondary: UsageQuery) {
        val [start, end] = dateParams.getStartEnd()
        val query = CustomQuery.from(primary, secondary)
        // Other users' usage has no known state, so a state filter could only ever show zero
        customQuery.value = if (app == otherUsersApp) query.copy(state = DataState.All) else query
        target.value = AppDetailTarget(app, start.toTimestamp(), end.toTimestamp())
    }

    fun updateCustomQuery(query: CustomQuery) {
        customQuery.value = query
    }

    fun dismiss() {
        target.value = null
    }
}

@Composable
private fun <T> loadFor(target: AppDetailTarget?, load: suspend (AppDetailTarget) -> T): T? {
    val loaded by produceState<Pair<AppDetailTarget, T>?>(null, target) {
        value = target?.let { it to load(it) }
    }
    return loaded?.takeIf { it.first == target }?.second
}
