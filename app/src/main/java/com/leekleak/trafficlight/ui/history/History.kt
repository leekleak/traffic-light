package com.leekleak.trafficlight.ui.history

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.SearchField
import com.leekleak.core.ui.components.ShizukuStoppedTag
import com.leekleak.core.ui.components.SlideAnimatedVisibility
import com.leekleak.core.ui.components.iconToggleButton
import com.leekleak.core.ui.navigation.LocalNavigationBarPadding
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.getName
import com.leekleak.core.util.rememberIs24HourFormat
import com.leekleak.core.util.toLocaleHourOnlyString
import com.leekleak.trafficlight.charts.LineGraph
import com.leekleak.trafficlight.charts.ScrollableBarGraph
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DayUsage
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.DropdownItem
import com.leekleak.trafficlight.database.HourUsage
import com.leekleak.trafficlight.database.TimespanUsage
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.AppManager.Companion.removedApp
import com.leekleak.trafficlight.model.AppManager.Companion.tetheringApp
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.search
import com.leekleak.trafficlight.ui.plans.AppSelector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds

val imageWidth = 32.dp

@Composable
fun History(
    uiState: HistoryUiState,
    refresh: () -> Unit,
    updateDateQuery: (day: LocalDate, timespan: Timespan) -> Unit,
    updateHourQuery: (Int) -> Unit,
    updateQuery: (Int, UsageQuery) -> Unit,
    updateQueryUID: (Int, Int) -> Unit,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    updateListQuery: (ListParam) -> Unit,
    persistFilters: () -> Unit,
    resetFilters: () -> Unit,
    packageSettingsIntent: suspend (Int) -> Intent?,
) {
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }

    val totalMaximum = remember(uiState.timespanUsage) {
        uiState.timespanUsage.appUsages.maxOfOrNull { max(it.usage.usage1, it.usage.usage2) } ?: 0
    }
    var selectedApp by remember { mutableStateOf<AppUsage?>(null) }
    var showFilter by remember { mutableStateOf(false) }
    if (showFilter) HistoryFilter(
        uiState = uiState,
        updateDateQuery = updateDateQuery,
        updateQuery = updateQuery,
        updateQueryUID = updateQueryUID,
        updateListQuery = updateListQuery,
        persistFilters = persistFilters,
        resetFilters = resetFilters,
    ) { showFilter = false }

    selectedApp?.let { item ->
        AppDetailSheet(
            app = item.app,
            usageQueries = uiState.queries,
            usage1 = item.usage.usage1,
            usage2 = item.usage.usage2,
            maximum = totalMaximum,
            updateQueries = updateQueries,
            packageSettingsIntent = packageSettingsIntent,
            onDismissRequest = { selectedApp = null },
        )
    }

    HazeScaffold(
        title = stringResource(R.string.history),
        scrollState = null,
        backAction = BackAction.None,
        extraPadding = LocalNavigationBarPadding.current,
        actions = {
            if (uiState.showShizukuNotRunning) {
                ShizukuStoppedTag()
            }
            IconButton(onClick = { showFilter = true }) {
                BadgedBox({ if (uiState.filtersChanged) Badge() }) {
                    Icon(
                        painter = painterResource(R.drawable.filter_list),
                        contentDescription = stringResource(R.string.filter)
                    )
                }
            }
        }
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val startPadding = remember(paddingValues, layoutDirection) {
            paddingValues.calculateStartPadding(layoutDirection)
        }
        val endPadding = remember(paddingValues, layoutDirection) {
            paddingValues.calculateEndPadding(layoutDirection)
        }
        val listContentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = paddingValues.calculateBottomPadding()
        )
        val isWidescreen = currentWindowAdaptiveInfoV2()
            .windowSizeClass
            .isWidthAtLeastBreakpoint(600)
        val listState = rememberLazyListState()

        if (isWidescreen) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = paddingValues.calculateTopPadding(), start = startPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HistoryGraphAndFilters(
                        uiState = uiState,
                        updateDateQuery = updateDateQuery,
                        updateHourQuery = updateHourQuery,
                    )
                    HistoryOverviewCard(uiState)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = paddingValues.calculateTopPadding())
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listContentPadding,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        state = listState
                    ) {
                        historyAppItems(
                            uiState = uiState,
                            onSelectApp = { selectedApp = it },
                            totalMaximum = totalMaximum,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = startPadding,
                    end = endPadding,
                    top = paddingValues.calculateTopPadding(),
                    bottom = paddingValues.calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                state = listState
            ) {
                item(key = "header", contentType = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HistoryGraphAndFilters(
                            uiState = uiState,
                            updateDateQuery = updateDateQuery,
                            updateHourQuery = updateHourQuery,
                        )
                        HistoryOverviewCard(uiState)
                    }
                }
                if (uiState.appFilterActive) {
                    item(key = "placeholder", contentType = "placeholder") {
                        AppListPlaceholder()
                    }
                } else {
                    historyAppItems(
                        uiState = uiState,
                        onSelectApp = { selectedApp = it },
                        totalMaximum = totalMaximum,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryGraphAndFilters(
    uiState: HistoryUiState,
    updateDateQuery: (day: LocalDate, timespan: Timespan) -> Unit,
    updateHourQuery: (Int) -> Unit,
) {
    val is24HourFormat by rememberIs24HourFormat()
    val hourGraphData = remember(uiState.hourList, is24HourFormat) {
        uiState.hourList.map { hour ->
            ScrollableBarData(
                y1 = hour.usage.usage1,
                y2 = hour.usage.usage2,
                label = hour.start.toLocalTime().toLocaleHourOnlyString(is24HourFormat),
            )
        }
    }
    val hourView = uiState.listParam == ListParam.HourList
    val showHourGraph = hourView && hourGraphData.isNotEmpty()

    Column(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedContent(hourView) { hours ->
            if (hours) {
                HourDaySelector(
                    timespanStartDate = uiState.timespanStartDate,
                    selectedDay = uiState.dateParams.day,
                    onSelectDay = { day -> updateDateQuery(day, Timespan.Day) },
                )
            } else {
                Box(Modifier.padding(horizontal = 4.dp)) {
                    TimespanSelector(
                        selectedTimespan = uiState.dateParams.timespan,
                        showWeek = false,
                        onSelectTimespan = {
                            updateDateQuery(uiState.dateParams.day, it)
                        },
                    )
                }
            }
        }
        ScrollableBarGraph(
            data = if (showHourGraph) hourGraphData else uiState.usage,
            minBarWidth = when (uiState.dateParams.timespan) {
                Timespan.Month -> 104.dp
                Timespan.Week -> 56.dp
                else -> 32.dp
            },
        ) {
            if (showHourGraph) {
                uiState.hourList.getOrNull(it)?.let { hour -> updateHourQuery(hour.start.hour) }
            } else {
                val index = it.toLong()
                val day = when (uiState.dateParams.timespan) {
                    Timespan.Day -> uiState.timespanStartDate.plusDays(index)
                    Timespan.Week -> uiState.timespanStartDate.plusWeeks(index)
                    Timespan.Month -> uiState.timespanStartDate.plusMonths(index)
                }
                updateDateQuery(day, uiState.dateParams.timespan)
            }
        }
    }
}

@Composable
private fun RowScope.UsageOverviewCard(
    usage: Long,
    background: Color = colorScheme.surfaceContainer,
    header: @Composable (Color) -> Unit,
) {
    val tint = contentColorFor(background)
    val usageString = remember(usage) { DataSize(usage).toString() }

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(background, MaterialTheme.shapes.small)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        header(tint)
        OverviewText(usageString, tint)
    }
}

@Composable
private fun OverviewText(text: String, tint: Color) {
    Text(
        text = text,
        maxLines = 2,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        overflow = TextOverflow.Ellipsis,
        color = tint
    )
}

@Composable
private fun HistoryOverviewCard(
    uiState: HistoryUiState,
) {
    val validQueries = listOf(uiState.query1, uiState.query2).filter { it.dataType != DataType.None }
    if (validQueries.isEmpty()) return
    val showDirection = validQueries.size == 1 && validQueries.first().dataDirection == DataDirection.Bidirectional

    Row(
        modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth().height(IntrinsicSize.Max).clip(MaterialTheme.shapes.large),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showDirection) {
            val isFirst = uiState.query1.dataType != DataType.None
            val query = if (isFirst) uiState.query1 else uiState.query2
            val split = if (isFirst) uiState.timespanUsage.split1 else uiState.timespanUsage.split2
            UsageOverviewCard(
                usage = split.upload,
            ) {
                Icon(
                    painter = painterResource(DataDirection.Upload.iconRes),
                    contentDescription = stringResource(R.string.upload),
                    tint = it,
                )
            }
            UsageOverviewCard(
                usage = if (isFirst) {
                    uiState.timespanUsage.totalUsage.usage.usage1
                } else {
                    uiState.timespanUsage.totalUsage.usage.usage2
                },
                background = if (isFirst) colorScheme.primary else colorScheme.tertiary,
            ) { LegendIcons(query, it) }
            UsageOverviewCard(
                usage = split.download,
            ) {
                Icon(
                    painter = painterResource(DataDirection.Download.iconRes),
                    contentDescription = stringResource(R.string.download),
                    tint = it,
                )
            }
        } else {
            if (uiState.query1.dataType != DataType.None) {
                UsageOverviewCard(
                    usage = uiState.timespanUsage.totalUsage.usage.usage1,
                    background = colorScheme.primary,
                ) { LegendIcons(uiState.query1, it) }
            }
            if (validQueries.size == 2) {
                UsageOverviewCard(
                    usage = uiState.timespanUsage.totalUsage.usage.totalUsage,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.apps),
                        contentDescription = stringResource(R.string.all_apps),
                        tint = it,
                    )
                }
            }
            if (uiState.query2.dataType != DataType.None) {
                UsageOverviewCard(
                    usage = uiState.timespanUsage.totalUsage.usage.usage2,
                    background = colorScheme.tertiary,
                ) { LegendIcons(uiState.query2, it) }
            }
        }
    }
}
private fun LazyListScope.historyAppItems(
    uiState: HistoryUiState,
    onSelectApp: (AppUsage) -> Unit,
    totalMaximum: Long,
) {
    items(uiState.timespanUsage.appUsages, key = { it.app.uid }, contentType = { "app" }) { item ->
        AppItem(
            usageQueries = uiState.queries,
            usage1 = item.usage.usage1,
            usage2 = item.usage.usage2,
            maximum = totalMaximum,
            onClick = { onSelectApp(item) }
        ) {
            item.app.GetIcon(Modifier.size(imageWidth))
        }
    }
}

@Composable
private fun LazyItemScope.AppListPlaceholder() {
    Box(
        modifier = Modifier
            .padding(top = 8.dp)
            .background(colorScheme.surfaceContainer)
            .fillMaxWidth()
            .fillParentMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.filter_list),
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.nothing_to_show_for_filter),
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LegendIcons(
    usageQuery: UsageQuery,
    tint: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(usageQuery.dataType.iconRes),
            contentDescription = stringResource(usageQuery.dataType.nameRes),
            tint = tint
        )

        AnimatedVisibility(usageQuery.dataDirection != DataDirection.Bidirectional) {
            Icon(
                painter = painterResource(usageQuery.dataDirection.iconRes),
                contentDescription = stringResource(usageQuery.dataDirection.nameRes),
                tint = tint
            )
        }
        AnimatedVisibility(usageQuery.dataUID != allApp) {
            usageQuery.dataUID.GetIcon(Modifier.size(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryFilter(
    uiState: HistoryUiState,
    updateDateQuery: (day: LocalDate, timespan: Timespan) -> Unit,
    updateQuery: (Int, UsageQuery) -> Unit,
    updateQueryUID: (Int, Int) -> Unit,
    updateListQuery: (ListParam) -> Unit,
    persistFilters: () -> Unit,
    resetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val font = remember { googleSans(weight = 600f) }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet (
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(modifier = Modifier.systemBarsPadding()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = stringResource(R.string.filter),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    fontFamily = font
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistoryItemSettings(
                        appDirectory = uiState.appDirectory,
                        updateQuery = updateQuery,
                        updateQueryUID = updateQueryUID,
                        title = stringResource(R.string.primary),
                        n = 1,
                        query = uiState.queries.first
                    )
                    HistoryItemSettings(
                        appDirectory = uiState.appDirectory,
                        updateQuery = updateQuery,
                        updateQueryUID = updateQueryUID,
                        title = stringResource(R.string.secondary),
                        n = 2,
                        query = uiState.queries.second
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    text = stringResource(R.string.graph),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    fontFamily = font
                )

                val dayGraphText = stringResource(R.string.day_graph)
                val hourGraphText = stringResource(R.string.hour_graph)
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        4.dp,
                        Alignment.CenterHorizontally
                    ),
                    expandedRatio = 0.05f,
                    overflowIndicator = {}
                ) {
                    iconToggleButton(
                        onSelect = { updateListQuery(ListParam.AppList) },
                        text = dayGraphText,
                        icon = { Icon(painterResource(R.drawable.query_stats), null) },
                        selected = uiState.listParam == ListParam.AppList,
                        weight = 1f
                    )
                    iconToggleButton(
                        onSelect = { updateListQuery(ListParam.HourList) },
                        text = hourGraphText,
                        icon = { Icon(painterResource(R.drawable.clock_analog), null) },
                        selected = uiState.listParam == ListParam.HourList,
                        weight = 1f
                    )
                }
                SlideAnimatedVisibility(uiState.listParam == ListParam.AppList) {
                    TimespanSelector(
                        selectedTimespan = uiState.dateParams.timespan,
                        onSelectTimespan = { updateDateQuery(uiState.dateParams.day, it) },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState(Int.MAX_VALUE))
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                val contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                Spacer(Modifier.width(8.dp))
                Button (
                    onClick = {
                        resetFilters()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    enabled = uiState.filtersChanged,
                    contentPadding = contentPadding,
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.reset_wrench), null)
                        Text(stringResource(R.string.reset))
                    }
                }
                Button (
                    onClick = {
                        persistFilters()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    enabled = uiState.filtersChanged,
                    contentPadding = contentPadding,
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.archive), null)
                        Text(stringResource(R.string.set_as_default))
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
fun RowScope.HistoryItemSettings(
    appDirectory: List<DataUID>,
    updateQuery: (Int, UsageQuery) -> Unit,
    updateQueryUID: (Int, Int) -> Unit,
    title: String,
    n: Int,
    query: UsageQuery
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current

    Column (modifier = Modifier.weight(1f)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (n == 1) colorScheme.primary else colorScheme.tertiary,
        )
        FilterDropdownButton(
            n = n,
            enabled = true,
            onSelect = {
                updateQuery(n, query.copy(dataType = it))
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            text = stringResource(query.dataType.nameRes),
            items = DataType.entries
        ) {
            Icon(painterResource(query.dataType.iconRes), null)
        }
        FilterDropdownButton(
            n = n,
            enabled = query.dataType != DataType.None,
            onSelect = {
                updateQuery(n, query.copy(dataDirection = it))
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            text = stringResource(query.dataDirection.nameRes),
            items = DataDirection.entries
        ) {
            Icon(painterResource(query.dataDirection.iconRes), null)
        }

        var showAppPicker by remember { mutableStateOf(false) }
        FilterButton(
            n = n,
            enabled = query.dataType != DataType.None,
            onClick = {
                showAppPicker = true
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            text = query.dataUID.getName(context)
        ) {
            query.dataUID.GetIcon(Modifier.size(24.dp))
        }

        if (showAppPicker) {
            AppSearchDialog (
                apps = appDirectory,
                onSelect = { uid ->
                    updateQueryUID(n, uid)
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            ){
                showAppPicker = false
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, FlowPreview::class)
private fun AppSearchDialog(
    apps: List<DataUID>,
    onSelect: (uid: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden)
    ModalBottomSheet (
        modifier = Modifier.imePadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        val textFieldState = rememberTextFieldState()
        val focusRequester = remember { FocusRequester() }
        val keyboardState by rememberUpdatedState(WindowInsets.isImeVisible)
        var searchFocused by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        LaunchedEffect(keyboardState) {
            if (!keyboardState && searchFocused) {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onDismiss()
                }
            }
            else if (keyboardState) {
                searchFocused = true
            }
        }

        val searchResults by produceState(initialValue = apps, apps) {
            snapshotFlow { textFieldState.text.toString() }
                .debounce(150.milliseconds)
                .collect { text ->
                    value = withContext(Dispatchers.Default) {
                        apps.search(text, context)
                    }
                }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppSelector(searchResults, Modifier.fillMaxWidth()) { uid -> onSelect(uid) }
            Box(Modifier.padding(horizontal = 8.dp)) {
                SearchField(
                    modifier = Modifier.focusRequester(focusRequester),
                    textFieldState = textFieldState,
                    placeholder = stringResource(R.string.search),
                    icon = R.drawable.search
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterButton(
    n: Int,
    enabled: Boolean,
    onClick: (() -> Unit),
    text: String,
    icon: @Composable (() -> Unit)
) {
    val state = rememberTooltipState()
    TooltipBox(
        modifier = Modifier.fillMaxWidth(),
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above,
            4.dp
        ),
        tooltip = { PlainTooltip { Text(text) } },
        state = state
    ) {
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (n == 1) colorScheme.primary else colorScheme.tertiary,
                contentColor = if (n == 1) colorScheme.onPrimary else colorScheme.onTertiary
            ),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
            onClick = onClick
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon()
                Text(text, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun <T : DropdownItem> FilterDropdownButton(
    n: Int,
    enabled: Boolean,
    onSelect: (item: T) -> Unit,
    items: List<T>,
    text: String,
    icon: @Composable (() -> Unit)
) {
    val scrollState = rememberScrollState()
    var expanded by remember { mutableStateOf(false)}
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentSize(Alignment.TopStart)
    ) {
        FilterButton(
            n = n,
            enabled = enabled,
            onClick = {expanded = true},
            text = text,
            icon = icon
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            scrollState = scrollState,
        ) {
            items.forEach {
                it.DropdownMenuItem { onSelect(it) }
            }
        }
    }
}

@Composable
fun AppItem(
    modifier: Modifier = Modifier,
    usageQueries: Pair<UsageQuery, UsageQuery>,
    usage1: Long,
    usage2: Long,
    maximum: Long,
    onClick: () -> Unit = {},
    icon: @Composable (() -> Unit)
) {
    val haptic = LocalHapticFeedback.current
    val graphUsage1 = if (usageQueries.first.dataType != DataType.None) usage1 else null
    val graphUsage2 = if (usageQueries.second.dataType != DataType.None) usage2 else null

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable {
                onClick()
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
            .padding(vertical = 1.dp)
    ) {
        LineGraph(
            maximum = maximum,
            data = Pair(graphUsage1, graphUsage2),
            icon = { Box(modifier = Modifier.padding(start = 4.dp)) { icon() } },
        )
    }
}

@Composable
fun LineGraphHeader(usageQueries: Pair<UsageQuery, UsageQuery>) {
    val context = LocalContext.current

    Column (Modifier.fillMaxWidth()) {
        Row {
            if (usageQueries.first.dataType != DataType.None) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = usageQueries.first.toString(context),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.tertiary
                )
            }
            if (usageQueries.second.dataType != DataType.None) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = usageQueries.second.toString(context),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.tertiary
                )
            }
        }
    }
}

private fun sampleHistoryUiState(): HistoryUiState {
    val today = LocalDate.now()
    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val usage = (0 until MAX_DAYS).map { index ->
        val day = today.minusDays((MAX_DAYS - 1 - index).toLong())
        ScrollableBarData(
            label = day.dayOfMonth.toString(),
            highlight = day.dayOfWeek == firstDayOfWeek,
            monthLabel = if (day.dayOfMonth == 1) {
                day.month.getName(TextStyle.FULL_STANDALONE)
            } else {
                null
            },
            y1 = 1_200_000_000L * ((index * 7) % 9 + 1),
            y2 = 800_000_000L * ((index * 3) % 5 + 1),
        )
    }
    return HistoryUiState(
        usage = usage,
        timespanUsage = TimespanUsage(
            totalUsage = AppUsage(allApp, DayUsage(usage1 = 6_400_000_000L, usage2 = 4_200_000_000L)),
            appUsages = listOf(
                AppUsage(tetheringApp, DayUsage(usage1 = 1_800_000_000L, usage2 = 320_000_000L)),
                AppUsage(removedApp, DayUsage(usage1 = 240_000_000L, usage2 = 90_000_000L)),
                AppUsage(otherUsersApp, DayUsage(usage1 = 96_000_000L, usage2 = 12_000_000L)),
            ),
            split1 = DirectionSplit(upload = 2_100_000_000L, download = 4_300_000_000L),
            split2 = DirectionSplit(upload = 1_500_000_000L, download = 2_700_000_000L),
        ),
    )
}

private fun sampleHourUiState(): HistoryUiState {
    val today = LocalDate.now()
    val hourList = (0 until 24 step 2).map { hour ->
        val start = today.atTime(hour, 0)
        HourUsage(
            start = start,
            end = start.plusHours(2),
            usage = DayUsage(
                date = today,
                usage1 = 300_000_000L * ((hour * 5) % 7 + 1),
                usage2 = 150_000_000L * ((hour * 3) % 4 + 1),
            ),
        )
    }
    return sampleHistoryUiState().copy(
        listParam = ListParam.HourList,
        selectedHour = 22,
        hourList = hourList,
    )
}

@PreviewLightDark
@Composable
private fun HistoryPreview() {
    AppTheme {
        History(
            uiState = sampleHistoryUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateHourQuery = {},
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            updateListQuery = {},
            persistFilters = {},
            resetFilters = {},
            packageSettingsIntent = { null },
        )
    }
}

@PreviewLightDark
@Composable
private fun HistoryHourPreview() {
    AppTheme {
        History(
            uiState = sampleHourUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateHourQuery = {},
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            updateListQuery = {},
            persistFilters = {},
            resetFilters = {},
            packageSettingsIntent = { null },
        )
    }
}

@PreviewLightDark
@Composable
private fun HistoryDirectionalPreview() {
    AppTheme {
        History(
            uiState = sampleHistoryUiState().copy(
                query2 = UsageQuery(DataType.None),
            ),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateHourQuery = {},
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            updateListQuery = {},
            persistFilters = {},
            resetFilters = {},
            packageSettingsIntent = { null },
        )
    }
}
