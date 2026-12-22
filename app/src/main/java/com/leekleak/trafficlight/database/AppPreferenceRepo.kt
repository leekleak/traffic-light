package com.leekleak.trafficlight.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.leekleak.core.ui.theme.Theme
import com.leekleak.core.util.valueOfOrNull
import com.leekleak.trafficlight.ui.overview.OverviewRange
import com.leekleak.trafficlight.ui.tools.notification.NotificationAccent
import com.leekleak.trafficlight.ui.tools.notification.SpeedNotificationType
import com.leekleak.trafficlight.ui.tools.overlay.DEFAULT_OVERLAY_SPACING
import com.leekleak.trafficlight.ui.tools.overlay.GraphOverlaySize
import com.leekleak.trafficlight.ui.tools.overlay.OverlayType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.appPreferences: DataStore<Preferences> by preferencesDataStore(name = "settings")

class AppPreferenceRepo (
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dataStore get() = context.appPreferences
    private val data get() = dataStore.data

    val notification: Flow<Boolean> = data.map { it[NOTIFICATION] ?: false }.distinctUntilChanged()
    suspend fun setNotification(value: Boolean) = dataStore.edit { it[NOTIFICATION] = value }

    val modeAOD: Flow<Boolean> = data.map { it[MODE_AOD] ?: false }.distinctUntilChanged()
    suspend fun setModeAOD(value: Boolean) = dataStore.edit { it[MODE_AOD] = value }

    val speedBits: Flow<Boolean> = data.map { it[SPEED_BITS] ?: false }.distinctUntilChanged()
    suspend fun setSpeedBits(value: Boolean) = dataStore.edit { it[SPEED_BITS] = value }

    val notificationType: Flow<SpeedNotificationType> = data
        .map { prefs ->
            prefs[NOTIFICATION_TYPE]?.let { valueOfOrNull<SpeedNotificationType>(it) }
                ?: SpeedNotificationType.Classic
        }
        .distinctUntilChanged()
    suspend fun setNotificationType(value: SpeedNotificationType) = dataStore.edit { it[NOTIFICATION_TYPE] = value.name }

    val notificationAccent: Flow<NotificationAccent> = data
        .map { prefs ->
            prefs[NOTIFICATION_ACCENT]?.let { valueOfOrNull<NotificationAccent>(it) }
                ?: NotificationAccent.Default
        }
        .distinctUntilChanged()
    suspend fun setNotificationAccent(value: NotificationAccent) = dataStore.edit { it[NOTIFICATION_ACCENT] = value.name }

    val forceFallback: Flow<Boolean> = data.map { it[FORCE_FALLBACK] ?: false }.distinctUntilChanged()
    suspend fun setForceFallback(value: Boolean) = dataStore.edit { it[FORCE_FALLBACK] = value }

    val overlay: Flow<Boolean> = data.map { it[OVERLAY] ?: false }.distinctUntilChanged()
    suspend fun setOverlay(value: Boolean) = dataStore.edit { it[OVERLAY] = value }

    val overlayType: Flow<OverlayType> = data
        .map { prefs -> prefs[OVERLAY_TYPE]?.let { valueOfOrNull<OverlayType>(it) } ?: OverlayType.Graph }
        .distinctUntilChanged()
    suspend fun setOverlayType(value: OverlayType) = dataStore.edit { it[OVERLAY_TYPE] = value.name }

    val overlayGraphSize: Flow<GraphOverlaySize> = data
        .map { prefs -> prefs[OVERLAY_GRAPH_SIZE]?.let { valueOfOrNull<GraphOverlaySize>(it) } ?: GraphOverlaySize.Medium }
        .distinctUntilChanged()
    suspend fun setOverlayGraphSize(value: GraphOverlaySize) = dataStore.edit { it[OVERLAY_GRAPH_SIZE] = value.name }

    val overlayPortraitOnly: Flow<Boolean> = data.map { it[OVERLAY_PORTRAIT_ONLY] ?: false }.distinctUntilChanged()
    suspend fun setOverlayPortraitOnly(value: Boolean) = dataStore.edit { it[OVERLAY_PORTRAIT_ONLY] = value }

    val overlaySpacing: Flow<Int> = data.map { it[OVERLAY_SPACING] ?: DEFAULT_OVERLAY_SPACING }.distinctUntilChanged()
    suspend fun setOverlaySpacing(value: Int) = dataStore.edit { it[OVERLAY_SPACING] = value }

    val overlaySlim: Flow<Boolean> = data.map { it[OVERLAY_SLIM] ?: false }.distinctUntilChanged()
    suspend fun setOverlaySlim(value: Boolean) = dataStore.edit { it[OVERLAY_SLIM] = value }

    /** X is the offset from the horizontal center of the screen, Y is the offset from the top. */
    val overlayPosition: Flow<Pair<Int, Int>?> = data
        .map { prefs ->
            val x = prefs[OVERLAY_X]
            val y = prefs[OVERLAY_Y]
            if (x != null && y != null) x to y else null
        }
        .distinctUntilChanged()
    suspend fun setOverlayPosition(x: Int, y: Int) = dataStore.edit {
        it[OVERLAY_X] = x
        it[OVERLAY_Y] = y
    }
    suspend fun resetOverlayPosition() = dataStore.edit {
        it.remove(OVERLAY_X)
        it.remove(OVERLAY_Y)
    }

    val speedThreshold: Flow<Boolean> = data.map { it[SPEED_THRESHOLD] ?: false }.distinctUntilChanged()
    suspend fun setSpeedThreshold(value: Boolean) = dataStore.edit { it[SPEED_THRESHOLD] = value }

    val speedThresholdKb: Flow<Long> = data.map { it[SPEED_THRESHOLD_KB] ?: -1L }.distinctUntilChanged()
    suspend fun setSpeedThresholdKb(value: Long) = dataStore.edit { it[SPEED_THRESHOLD_KB] = value }

    val speedMetric: Flow<Boolean> = data.map { it[SPEED_METRIC] ?: true }.distinctUntilChanged()
    suspend fun setSpeedMetric(value: Boolean) = dataStore.edit { it[SPEED_METRIC] = value }

    val sizeMetric: Flow<Boolean> = data.map { it[SIZE_METRIC] ?: false }.distinctUntilChanged()
    suspend fun setSizeMetric(value: Boolean) = dataStore.edit { it[SIZE_METRIC] = value }
    
    // important setting, so force load asap.
    val theme: StateFlow<Theme> = data
        .map { prefs -> prefs[THEME]?.let { valueOfOrNull<Theme>(it) } ?: Theme.AutoMaterial }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, Theme.AutoMaterial)
    suspend fun setTheme(value: Theme) = dataStore.edit { it[THEME] = value.name }

    val blur: Flow<Boolean> = data.map { prefs -> prefs[BLUR] ?: true }.distinctUntilChanged()
    suspend fun setBlur(value: Boolean) = dataStore.edit { it[BLUR] = value }

    val shizukuPermissionGranted: Flow<Boolean> = data.map { it[SHIZUKU_PERMISSION_GRANTED] ?: false }.distinctUntilChanged()
    suspend fun setShizukuPermissionGranted(value: Boolean) = dataStore.edit { it[SHIZUKU_PERMISSION_GRANTED] = value }

    val overviewDataType: Flow<DataType> = data.map { prefs -> prefs[OVERVIEW_DATA_TYPE]?.let { valueOfOrNull<DataType>(it) } ?: DataType.Mobile }.distinctUntilChanged()
    suspend fun setOverviewDataType(value: DataType) = dataStore.edit { it[OVERVIEW_DATA_TYPE] = value.name }

    val overviewRange: Flow<OverviewRange> = data.map { prefs -> prefs[OVERVIEW_RANGE]?.let { valueOfOrNull<OverviewRange>(it) } ?: OverviewRange.Today }.distinctUntilChanged()
    suspend fun setOverviewRange(value: OverviewRange) = dataStore.edit { it[OVERVIEW_RANGE] = value.name }

    val overviewHintDismissed: Flow<Boolean> = data.map { it[OVERVIEW_HINT_DISMISSED] ?: false }.distinctUntilChanged()
    suspend fun setOverviewHintDismissed(value: Boolean) = dataStore.edit { it[OVERVIEW_HINT_DISMISSED] = value }

    private companion object {
        private val NOTIFICATION = booleanPreferencesKey("notification")
        private val NOTIFICATION_TYPE = stringPreferencesKey("notification_type")
        private val NOTIFICATION_ACCENT = stringPreferencesKey("notification_accent")
        private val OVERLAY = booleanPreferencesKey("overlay")
        private val OVERLAY_TYPE = stringPreferencesKey("overlay_type")
        private val OVERLAY_GRAPH_SIZE = stringPreferencesKey("overlay_graph_size")
        private val OVERLAY_PORTRAIT_ONLY = booleanPreferencesKey("overlay_portrait_only")
        private val OVERLAY_SPACING = intPreferencesKey("overlay_spacing")
        private val OVERLAY_SLIM = booleanPreferencesKey("overlay_slim")
        private val OVERLAY_X = intPreferencesKey("overlay_center_x")
        private val OVERLAY_Y = intPreferencesKey("overlay_y")
        private val MODE_AOD = booleanPreferencesKey("mode_aod")
        private val SPEED_BITS = booleanPreferencesKey("speed_bits")
        private val FORCE_FALLBACK = booleanPreferencesKey("force_fallback")
        private val SPEED_THRESHOLD = booleanPreferencesKey("speed_threshold")
        private val SPEED_THRESHOLD_KB = longPreferencesKey("speed_threshold_kb")
        private val SPEED_METRIC = booleanPreferencesKey("speed_metric")
        private val SIZE_METRIC = booleanPreferencesKey("size_metric")
        private val THEME = stringPreferencesKey("theme")
        private val BLUR = booleanPreferencesKey("blur")
        private val SHIZUKU_PERMISSION_GRANTED = booleanPreferencesKey("shizuku_tracking")
        private val OVERVIEW_DATA_TYPE = stringPreferencesKey("overview_data_type")
        private val OVERVIEW_RANGE = stringPreferencesKey("overview_range")
        private val OVERVIEW_HINT_DISMISSED = booleanPreferencesKey("overview_hint_dismissed")
    }
}