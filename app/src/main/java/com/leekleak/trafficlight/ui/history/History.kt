package com.leekleak.trafficlight.ui.history

import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.toShape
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
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.SearchField
import com.leekleak.core.ui.components.ShizukuStoppedTag
import com.leekleak.core.ui.navigation.LocalNavigationBarPadding
import com.leekleak.core.ui.navigation.useTwoPaneLayout
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.getName
import com.leekleak.core.util.toHourString
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.charts.LineGraph
import com.leekleak.trafficlight.charts.ScrollableBarGraph
import com.leekleak.trafficlight.charts.StreamingBarSource
import com.leekleak.trafficlight.charts.model.BarValue
import com.leekleak.trafficlight.charts.model.ScrollableBarMeta
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DayUsage
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.LabelIconProvider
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
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds

val imageWidth = 32.dp

@Composable
fun History(
    uiState: HistoryUiState,
    appDetailState: AppDetailUiState,
    refresh: () -> Unit,
    updateDateQuery: (time: LocalDateTime, timespan: Timespan) -> Unit,
    updateQuery: (Int, UsageQuery) -> Unit,
    updateQueryUID: (Int, Int) -> Unit,
    updateQueries: (UsageQuery, UsageQuery) -> Unit,
    persistFilters: () -> Unit,
    resetFilters: () -> Unit,
    openAppDetail: (DataUID) -> Unit,
    updateCustomQuery: (CustomQuery) -> Unit,
    dismissAppDetail: () -> Unit,
) {
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }

    val totalMaximum = remember(uiState.timespanUsage) {
        uiState.timespanUsage.appUsages.maxOfOrNull { max(it.usage.usage1, it.usage.usage2) } ?: 0
    }
    val showAllApps = {
        updateQueries(
            uiState.query1.copy(dataUID = allApp),
            uiState.query2.copy(dataUID = allApp),
        )
    }
    var showFilter by remember { mutableStateOf(false) }
    if (showFilter) HistoryFilter(
        uiState = uiState,
        updateDateQuery = updateDateQuery,
        updateQuery = updateQuery,
        updateQueryUID = updateQueryUID,
        persistFilters = persistFilters,
        resetFilters = resetFilters,
    ) { showFilter = false }

    AppDetailSheet(
        uiState = appDetailState,
        usageQueries = uiState.queries,
        updateQueries = updateQueries,
        updateCustomQuery = updateCustomQuery,
        onDismissRequest = dismissAppDetail,
    )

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
            top = paddingValues.calculateTopPadding() + 16.dp,
            end = 16.dp,
            bottom = paddingValues.calculateBottomPadding()
        )
        val twoPane = useTwoPaneLayout()
        val listState = rememberLazyListState()
        val railInset = LocalNavigationBarPadding.current.calculateEndPadding(layoutDirection)

        if (twoPane) {
            Row(
                modifier = Modifier.fillMaxSize().padding(end = railInset),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = paddingValues.calculateTopPadding(),
                            start = startPadding,
                            bottom = paddingValues.calculateBottomPadding(),
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HistoryGraphAndFilters(
                        uiState = uiState,
                        updateDateQuery = updateDateQuery,
                    )
                    HistoryOverviewCard(uiState)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = listContentPadding,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    state = listState
                ) {
                    historyAppItems(
                        uiState = uiState,
                        onSelectApp = openAppDetail,
                        onShowAllApps = showAllApps,
                        totalMaximum = totalMaximum,
                        fillHeight = true,
                    )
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
                            graphBleed = PaddingValues(end = railInset),
                        )
                        HistoryOverviewCard(uiState)
                    }
                }
                historyAppItems(
                    uiState = uiState,
                    onSelectApp = openAppDetail,
                    onShowAllApps = showAllApps,
                    totalMaximum = totalMaximum,
                )
            }
        }
    }
}

@Composable
private fun HistoryGraphAndFilters(
    uiState: HistoryUiState,
    updateDateQuery: (time: LocalDateTime, timespan: Timespan) -> Unit,
    graphBleed: PaddingValues = PaddingValues(),
) {
    val font = remember { googleSans(weight = 600f) }

    Column(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = timespanTitle(uiState.dateParams),
            fontFamily = font,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ScrollableBarGraph(
            source = uiState.barSource,
            minBarWidth = when (uiState.dateParams.timespan) {
                Timespan.Month -> 104.dp
                Timespan.Week -> 56.dp
                else -> 32.dp
            },
            initialSelectedIndex = uiState.selectedIndex,
            bleed = graphBleed,
        ) {
            val timespan = uiState.dateParams.timespan
            val start = uiState.timespanStartDate.atStartOfDay()
            val time = when (timespan) {
                Timespan.Hour -> start.plusHours(2L * it)
                Timespan.Day -> start.plusDays(it.toLong())
                Timespan.Week -> start.plusWeeks(it.toLong())
                Timespan.Month -> start.plusMonths(it.toLong())
            }
            updateDateQuery(time, timespan)
        }
    }
}

@Composable
private fun timespanTitle(dateParams: DateParams): String {
    val context = LocalContext.current
    return remember(dateParams, context) {
        val [start, end] = dateParams.getStartEnd()
        val flags = when (dateParams.timespan) {
            Timespan.Hour -> DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR
            Timespan.Day -> DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_NO_YEAR
            Timespan.Week -> DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR
            Timespan.Month -> DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_SHOW_YEAR
        } or DateUtils.FORMAT_SHOW_DATE
        DateUtils.formatDateRange(context, start.toTimestamp(), end.toTimestamp(), flags)
    }
}

@Composable
private fun RowScope.UsageOverviewCard(
    usage: Long,
    background: Color = colorScheme.surfaceContainerHigh,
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
    onSelectApp: (DataUID) -> Unit,
    onShowAllApps: () -> Unit,
    totalMaximum: Long,
    fillHeight: Boolean = false,
) {
    if (uiState.appFilterActive) {
        item(key = "placeholder", contentType = "placeholder") {
            AppListPlaceholder(
                modifier = if (fillHeight) Modifier.fillParentMaxHeight() else Modifier,
                iconRes = R.drawable.filter_list,
                textRes = R.string.nothing_to_show_for_filter,
                onShowAllApps = onShowAllApps,
            )
        }
        return
    }
    if (uiState.usageLoaded && uiState.timespanUsage.appUsages.isEmpty()) {
        item(key = "placeholder", contentType = "placeholder") {
            AppListPlaceholder(
                modifier = if (fillHeight) Modifier.fillParentMaxHeight() else Modifier,
                iconRes = R.drawable.data_usage,
                textRes = R.string.no_usage_detected,
            )
        }
        return
    }
    items(uiState.timespanUsage.appUsages, key = { it.app.uid }, contentType = { "app" }) { item ->
        AppItem(
            usageQueries = uiState.queries,
            usage1 = item.usage.usage1,
            usage2 = item.usage.usage2,
            maximum = totalMaximum,
            onClick = { onSelectApp(item.app) }
        ) {
            item.app.GetIcon(Modifier.size(imageWidth))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppListPlaceholder(
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int,
    @StringRes textRes: Int,
    onShowAllApps: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(32.dp),
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
            )
        }
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.titleMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onShowAllApps != null) {
            Button(
                colors = ButtonDefaults.filledTonalButtonColors(),
                shape = MaterialTheme.shapes.large,
                onClick = {
                    onShowAllApps()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.apps), null)
                    Text(stringResource(R.string.all_apps))
                }
            }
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
            contentDescription = stringResource(usageQuery.dataType.labelRes),
            tint = tint
        )

        AnimatedVisibility(usageQuery.dataDirection != DataDirection.Bidirectional) {
            Icon(
                painter = painterResource(usageQuery.dataDirection.iconRes),
                contentDescription = stringResource(usageQuery.dataDirection.labelRes),
                tint = tint
            )
        }
        AnimatedVisibility(usageQuery.dataState != DataState.All) {
            Icon(
                painter = painterResource(usageQuery.dataState.iconRes),
                contentDescription = stringResource(usageQuery.dataState.labelRes),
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
    updateDateQuery: (time: LocalDateTime, timespan: Timespan) -> Unit,
    updateQuery: (Int, UsageQuery) -> Unit,
    updateQueryUID: (Int, Int) -> Unit,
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
                TimespanSelector(
                    selectedTimespan = uiState.dateParams.timespan,
                    onSelectTimespan = { updateDateQuery(uiState.dateParams.time, it) },
                )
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
            selected = query.dataType,
            items = DataType.entries
        )
        FilterDropdownButton(
            n = n,
            enabled = query.dataType != DataType.None,
            onSelect = {
                updateQuery(n, query.copy(dataDirection = it))
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            selected = query.dataDirection,
            items = DataDirection.entries
        )
        FilterDropdownButton(
            n = n,
            enabled = query.dataType != DataType.None,
            onSelect = {
                updateQuery(n, query.copy(dataState = it))
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            selected = query.dataState,
            items = DataState.entries
        )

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
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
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
internal fun <T : LabelIconProvider> FilterDropdownButton(
    n: Int,
    enabled: Boolean,
    onSelect: (item: T) -> Unit,
    items: List<T>,
    selected: T,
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
            text = stringResource(selected.labelRes),
            icon = { Icon(painterResource(selected.iconRes), null) }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            scrollState = scrollState,
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(stringResource(item.labelRes)) },
                    onClick = { onSelect(item) },
                    leadingIcon = { Icon(painterResource(item.iconRes), null) },
                )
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
            usage1 = graphUsage1,
            usage2 = graphUsage2,
            icon = { Box(modifier = Modifier.padding(start = 4.dp)) { icon() } },
        )
    }
}

private fun sampleBarSource(bars: List<Pair<ScrollableBarMeta, BarValue>>) = StreamingBarSource(
    metas = bars.map { it.first },
    placeholders = bars.withIndex().associate { [i, bar] -> i to bar.second },
) { BarValue() }

private fun sampleHistoryUiState(): HistoryUiState {
    val today = LocalDate.now()
    val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val usage = (0 until MAX_DAYS).map { index ->
        val day = today.minusDays((MAX_DAYS - 1 - index).toLong())
        ScrollableBarMeta(
            label = day.dayOfMonth.toString(),
            highlight = day.dayOfWeek == firstDayOfWeek,
            monthLabel = if (day.dayOfMonth == 1) {
                day.month.getName(TextStyle.FULL_STANDALONE)
            } else {
                null
            },
        ) to BarValue(
            y1 = 1_200_000_000L * ((index * 7) % 9 + 1),
            y2 = 800_000_000L * ((index * 3) % 5 + 1),
        )
    }
    return HistoryUiState(
        barSource = sampleBarSource(usage),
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
        usageLoaded = true,
    )
}

private fun sampleHourUiState(): HistoryUiState {
    val start = LocalDate.now().minusDays(2).atStartOfDay()
    val usage = (0 until 36).map { index ->
        val slot = start.plusHours(2L * index)
        ScrollableBarMeta(
            label = slot.toLocalTime().toHourString(),
            highlight = slot.hour == 0,
            monthLabel = if (slot.hour == 0) slot.dayOfMonth.toString() else null,
        ) to BarValue(
            y1 = 300_000_000L * ((index * 5) % 7 + 1),
            y2 = 150_000_000L * ((index * 3) % 4 + 1),
        )
    }
    return sampleHistoryUiState().copy(
        barSource = sampleBarSource(usage),
        dateParams = DateParams(start.plusHours(70), Timespan.Hour),
    )
}

@PreviewLightDark
@Preview(name = "Widescreen", widthDp = 840, heightDp = 480)
@Composable
private fun HistoryPreview() {
    AppTheme {
        History(
            uiState = sampleHistoryUiState(),
            appDetailState = AppDetailUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            persistFilters = {},
            resetFilters = {},
            openAppDetail = {},
            updateCustomQuery = {},
            dismissAppDetail = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun HistoryHourPreview() {
    AppTheme {
        History(
            uiState = sampleHourUiState(),
            appDetailState = AppDetailUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            persistFilters = {},
            resetFilters = {},
            openAppDetail = {},
            updateCustomQuery = {},
            dismissAppDetail = {},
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
            appDetailState = AppDetailUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            persistFilters = {},
            resetFilters = {},
            openAppDetail = {},
            updateCustomQuery = {},
            dismissAppDetail = {},
        )
    }
}

@PreviewLightDark
@Preview(name = "Widescreen", widthDp = 840, heightDp = 480)
@Composable
private fun HistoryNoUsagePreview() {
    AppTheme {
        History(
            uiState = sampleHistoryUiState().copy(timespanUsage = TimespanUsage()),
            appDetailState = AppDetailUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            persistFilters = {},
            resetFilters = {},
            openAppDetail = {},
            updateCustomQuery = {},
            dismissAppDetail = {},
        )
    }
}

@PreviewLightDark
@Preview(name = "Widescreen", widthDp = 840, heightDp = 480)
@Composable
private fun HistoryAppFilterPreview() {
    AppTheme {
        History(
            uiState = sampleHistoryUiState().copy(
                query1 = UsageQuery(DataType.Mobile, dataUID = tetheringApp),
            ),
            appDetailState = AppDetailUiState(),
            refresh = {},
            updateDateQuery = { _, _ -> },
            updateQuery = { _, _ -> },
            updateQueryUID = { _, _ -> },
            updateQueries = { _, _ -> },
            persistFilters = {},
            resetFilters = {},
            openAppDetail = {},
            updateCustomQuery = {},
            dismissAppDetail = {},
        )
    }
}
