package com.leekleak.trafficlight.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.leekleak.core.R
import com.leekleak.core.ui.components.categoryTitle
import com.leekleak.core.ui.components.categoryTitleSmall
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.DataPlanSnapshot
import com.leekleak.trafficlight.model.DataPlanManager
import com.leekleak.trafficlight.ui.plans.DataPlanCard
import com.leekleak.trafficlight.ui.theme.AppThemeWrapper
import com.leekleak.trafficlight.widget.Widget.Companion.CARRIER_NAME
import com.leekleak.trafficlight.widget.Widget.Companion.SIM_NUMBER
import com.leekleak.trafficlight.widget.Widget.Companion.SUBSCRIBER_ID_HASH
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class WidgetConfigureActivity : ComponentActivity() {
    private val appPreferenceRepo: AppPreferenceRepo by inject()
    private val dataPlanManager: DataPlanManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_CANCELED, resultValue)

        setContent {
            AppThemeWrapper(appPreferenceRepo) {
                Scaffold { paddingValues ->
                    Content(appWidgetId, resultValue, paddingValues)
                }
            }
        }
    }

    @Composable
    private fun Content(appWidgetId: Int, resultValue: Intent, paddingValues: PaddingValues) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        val activePlans by remember { dataPlanManager.activePlans }.collectAsState(listOf())

        LazyColumn (
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = paddingValues
        ){
            categoryTitle { stringResource(R.string.add_widget) }
            categoryTitleSmall { stringResource(R.string.configured_plans) }
            items(activePlans, {it.hashedSubscriberID}) {
                fun onSelect() {
                    val glanceManager = GlanceAppWidgetManager(this@WidgetConfigureActivity)
                    val glanceId = glanceManager.getGlanceIdBy(appWidgetId)

                    scope.launch {
                        updateAppWidgetState(this@WidgetConfigureActivity, glanceId) { prefs ->
                            // Makes the refresh below always see a change and redraw
                            prefs.clear()
                            prefs[SUBSCRIBER_ID_HASH] = it.hashedSubscriberID
                            prefs[SIM_NUMBER] = it.simIndex + 1
                            prefs[CARRIER_NAME] = it.carrierName
                        }

                        setResult(RESULT_OK, resultValue)
                        startAlarmManager(context)
                        refreshWidget(this@WidgetConfigureActivity, glanceId)
                        finish()
                    }
                }
                val snapshot by produceState(DataPlanSnapshot()) {
                    dataPlanManager.getSnapshot(it)?.let { loaded -> value = loaded }
                }
                DataPlanCard(plan = it, planSnapshot = snapshot) { onSelect() }
            }
        }
    }
}