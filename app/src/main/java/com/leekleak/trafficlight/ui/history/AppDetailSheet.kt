package com.leekleak.trafficlight.ui.history

import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.core.R
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.DetailRow
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.formatted
import com.leekleak.core.util.openLink
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.LabelIconProvider
import com.leekleak.trafficlight.database.UsageBreakdown
import com.leekleak.trafficlight.database.UsageCell
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.AppManager.Companion.tetheringApp
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.DataUIDApp
import timber.log.Timber

private val horizontalPadding = 16.dp
private val criterionWidth = 160.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailSheet(
    uiState: AppDetailUiState,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    updateCustomQuery: (CustomQuery) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val app = uiState.app ?: return
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet (
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        AppDetailContent(
            app = app,
            uiState = uiState,
            usageQueries = usageQueries,
            updateQueries = updateQueries,
            updateCustomQuery = updateCustomQuery,
        )
    }
}

@Composable
private fun AppDetailContent(
    app: DataUID,
    uiState: AppDetailUiState,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    updateCustomQuery: (CustomQuery) -> Unit,
) {
    val context = LocalContext.current
    val font = remember { googleSans(weight = 600f) }
    val breakdown = uiState.breakdown
    val stateKnown = breakdown?.stateKnown != false

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(bottom = 16.dp, top = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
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

        CustomQuerySection(
            query = uiState.customQuery,
            usage = uiState.customUsage,
            stateEnabled = stateKnown,
            updateCustomQuery = updateCustomQuery,
        )
        Box(Modifier.padding(horizontal = horizontalPadding)) {
            CategoryTitleSmallText(stringResource(R.string.usage))
        }
        Column(
            modifier = Modifier.padding(horizontal = horizontalPadding).padding(bottom = 16.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(vertical = 8.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            UsageRow(DataType.Mobile, breakdown?.usage(DataType.Mobile))
            UsageRow(DataType.Wifi, breakdown?.usage(DataType.Wifi))

            HorizontalDivider()
            UsageRow(DataDirection.Upload, breakdown?.usage(direction = DataDirection.Upload))
            UsageRow(DataDirection.Download, breakdown?.usage(direction = DataDirection.Download))

            HorizontalDivider()
            for (state in listOf(DataState.Foreground, DataState.Background)) {
                UsageRow(state, breakdown?.takeIf { stateKnown }?.usage(state = state))
            }
        }

        AppDetailActions(
            app = app,
            uiState = uiState,
            usageQueries = usageQueries,
            updateQueries = updateQueries,
        )
    }
}

@Composable
private fun UsageRow(item: LabelIconProvider, usage: Long?) {
    DetailRow(
        icon = item.iconRes,
        label = stringResource(item.labelRes),
        value = usage?.let { DataSize(it).formatted(extraPrecision = true) } ?: "—"
    )
}

@Composable
private fun CustomQuerySection(
    query: CustomQuery,
    usage: Long?,
    stateEnabled: Boolean,
    updateCustomQuery: (CustomQuery) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    fun update(newQuery: CustomQuery) {
        updateCustomQuery(newQuery)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Box(Modifier.padding(horizontal = horizontalPadding).padding(top = 8.dp)) {
        CategoryTitleSmallText(stringResource(R.string.custom_query))
    }
    Column(
        Modifier
            .padding(horizontal = horizontalPadding)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.width(criterionWidth)) {
                FilterDropdownButton(
                    n = 1,
                    enabled = true,
                    onSelect = { update(query.copy(type = it)) },
                    selected = query.type,
                    items = DataType.entries - DataType.None,
                )
            }
            Box(Modifier.width(criterionWidth)) {
                FilterDropdownButton(
                    n = 1,
                    enabled = true,
                    onSelect = { update(query.copy(direction = it)) },
                    selected = query.direction,
                    items = DataDirection.entries,
                )
            }
            Box(Modifier.width(criterionWidth)) {
                FilterDropdownButton(
                    n = 1,
                    enabled = stateEnabled,
                    onSelect = { update(query.copy(state = it)) },
                    selected = query.state,
                    items = DataState.entries,
                )
            }
        }
        Column(
            modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val font = remember { googleSans(600f, roundness = 20f) }
            val text = usage?.let { DataSize(it).formatted(extraPrecision = true) } ?: "—"
            Text(text = text, fontFamily = font, fontSize = 36.sp)
        }
    }
}

@Composable
private fun AppDetailActions(
    app: DataUID,
    uiState: AppDetailUiState,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val activity = LocalActivity.current

    Row (
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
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
            FilledIconButton(
                enabled = uiState.launchIntent != null,
                onClick = {
                    uiState.launchIntent?.let { intent ->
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
                enabled = uiState.settingsIntent != null,
                onClick = {
                    uiState.settingsIntent?.let { intent -> activity?.startActivity(intent) }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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

@PreviewLightDark
@Composable
private fun AppDetailContentPreview() {
    val cells = buildMap {
        var bytes = 12_000_000L
        for (type in listOf(DataType.Mobile, DataType.Wifi)) {
            for (direction in listOf(DataDirection.Upload, DataDirection.Download)) {
                for (state in listOf(DataState.Foreground, DataState.Background)) {
                    put(UsageCell(type, direction, state), bytes)
                    bytes *= 3
                }
            }
        }
    }
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            AppDetailContent(
                app = tetheringApp,
                uiState = AppDetailUiState(
                    app = tetheringApp,
                    breakdown = UsageBreakdown(cells),
                    customQuery = CustomQuery(direction = DataDirection.Download),
                ),
                usageQueries = UsageQuery(DataType.Mobile) to UsageQuery(DataType.None),
                updateQueries = { _, _ -> },
                updateCustomQuery = {},
            )
        }
    }
}
