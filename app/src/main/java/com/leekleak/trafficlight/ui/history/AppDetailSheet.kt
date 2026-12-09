package com.leekleak.trafficlight.ui.history

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.trafficlight.charts.LineGraph
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.openLink
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.DataUIDApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailSheet(
    app: DataUID,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    usage1: Long,
    usage2: Long,
    maximum: Long,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    packageSettingsIntent: suspend (Int) -> Intent?,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val font = remember { googleSans(weight = 600f) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet (
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .systemBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                app.GetIcon(Modifier.size(52.dp))
                Text(
                    text = app.getName(context),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    fontFamily = font,
                )
            }
            LineGraphHeader(usageQueries)
            val graphUsage1 = if (usageQueries.first.dataType != DataType.None) usage1 else null
            val graphUsage2 = if (usageQueries.second.dataType != DataType.None) usage2 else null
            LineGraph(
                maximum = maximum,
                usage1 = graphUsage1,
                usage2 = graphUsage2,
                icon = { app.GetIcon(Modifier.size(32.dp)) },
            )
            AppDetailActions(
                app = app,
                usageQueries = usageQueries,
                updateQueries = updateQueries,
                packageSettingsIntent = packageSettingsIntent,
            )
        }
    }
}

@Composable
private fun AppDetailActions(
    app: DataUID,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    packageSettingsIntent: suspend (Int) -> Intent?,
) {
    val haptic = LocalHapticFeedback.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()

    Row (
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Button(
            modifier = Modifier.padding(end = 4.dp),
            shape = MaterialTheme.shapes.large,
            onClick = {
                updateQueries(
                    usageQueries.first.copy(dataUID = app),
                    usageQueries.second.copy(dataUID = app),
                )
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.custom), null)
                Text(stringResource(R.string.quick_filter))
            }
        }
        if (app is DataUIDApp) {
            val launchIntent by produceState<Intent?>(null, app.packageName) {
                value = withContext(Dispatchers.IO) {
                    activity?.packageManager?.getLaunchIntentForPackage(app.packageName)
                }
            }
            FilledIconButton(
                enabled = launchIntent != null,
                onClick = {
                    launchIntent?.let { intent ->
                        try {
                            activity?.startActivity(intent)
                        } catch (e: ActivityNotFoundException) {
                            Timber.e(e, "App not found for launch intent")
                        }
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            ) {
                Icon(
                    painterResource(R.drawable.open_in_new),
                    stringResource(R.string.open_app)
                )
            }
            FilledIconButton(
                onClick = {
                    scope.launch {
                        packageSettingsIntent(app.uid)?.let { intent ->
                            activity?.startActivity(intent)
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            ) {
                Icon(
                    painterResource(R.drawable.settings),
                    stringResource(R.string.settings)
                )
            }
        } else if (app == otherUsersApp) {
            Button(
                modifier = Modifier.padding(horizontal = 4.dp),
                shape = MaterialTheme.shapes.large,
                onClick = { openLink(activity, "https://github.com/leekleak/traffic-light/wiki/Troubleshooting#network-usage") },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.help), null)
                    Text(stringResource(R.string.help))
                }
            }
        }
    }
}
