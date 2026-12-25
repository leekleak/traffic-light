package com.leekleak.trafficlight.widget

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.leekleak.core.util.DataSize
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.model.DataPlanManager
import com.leekleak.trafficlight.widget.Widget.Companion.BACKGROUND
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_CONFIGURED
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_MAX
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_PROGRESS
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_RESET
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_UNIT
import com.leekleak.trafficlight.widget.Widget.Companion.LAST_USAGE
import com.leekleak.trafficlight.widget.Widget.Companion.SUBSCRIBER_ID_HASH
import kotlinx.coroutines.flow.first
import org.koin.mp.KoinPlatform
import timber.log.Timber
import java.text.DecimalFormat
import kotlin.math.round

suspend fun refreshWidgets(context: Context) {
    GlanceAppWidgetManager(context).getGlanceIds(Widget::class.java).forEach { id ->
        try {
            refreshWidget(context, id)
        } catch (e: Exception) {
            Timber.e(e, "Failed to refresh widget")
        }
    }
}

suspend fun refreshWidget(context: Context, id: GlanceId) {
    val hash = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[SUBSCRIBER_ID_HASH]
        ?: return

    val koin = KoinPlatform.getKoin()
    val dataPlanManager: DataPlanManager = koin.get()
    val appPreferenceRepo: AppPreferenceRepo = koin.get()

    val dataPlan = dataPlanManager.getPlan(hash)
    val snapshot = dataPlan?.let { dataPlanManager.getSnapshot(it) ?: return }
    val sizeMetric = appPreferenceRepo.sizeMetric.first()

    var changed = false
    updateAppWidgetState(context, id) { prefs ->
        val before = prefs.toPreferences()
        if (dataPlan != null && snapshot != null) {
            prefs.setPlan(context, dataPlan, snapshot, sizeMetric)
        } else {
            prefs.remove(LAST_USAGE)
        }
        changed = prefs != before
    }

    if (changed) {
        Timber.i("Updating widget")
        Widget().update(context, id)
    } else {
        Timber.i("Skipping widget update as state hasn't changed")
    }
}

private fun MutablePreferences.setPlan(
    context: Context,
    dataPlan: DataPlan,
    snapshot: DataPlanSnapshot,
    sizeMetric: Boolean,
) {
    val unit = snapshot.mainDataSizeUnit
    val usage = DataSize(snapshot.mainDataUsed).getAsUnit(unit, sizeMetric)
    val quota = dataPlan.mainDataSize.getAsUnit(unit, sizeMetric)
    val formatter = DecimalFormat("0.##")

    this[LAST_USAGE] = formatter.format(usage)
    this[LAST_MAX] = formatter.format(quota)
    this[LAST_UNIT] = unit.name
    this[LAST_RESET] = dataPlan.resetString(context)
    this[LAST_CONFIGURED] = dataPlan.configured
    this[BACKGROUND] = dataPlan.uiBackground
    if (quota != 0.0) {
        // Rounded like the usage text, so that invisible usage changes don't trigger a redraw
        this[LAST_PROGRESS] = (round(usage * 100) / 100 / quota).toFloat()
    } else {
        remove(LAST_PROGRESS)
    }
}
