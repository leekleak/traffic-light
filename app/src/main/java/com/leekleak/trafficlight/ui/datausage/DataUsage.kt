package com.leekleak.trafficlight.ui.datausage

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.navigation.LocalNavigationBarPadding
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.LocalSizeMetric
import java.time.LocalDate

private val MinTableWidth = 360.dp
private val RowHeight = 44.dp
private val CellSpacing = 4.dp
private val CellHorizontalPadding = 8.dp
private const val LoadingValue = "—"

// Weight of the date column relative to each numeric column.
private const val DateWeight = 1.3f
private const val NumericWeight = 1f

@Composable
fun DataUsage(
    uiState: DataUsageUiState,
    refresh: () -> Unit,
    askUsagePermission: (Activity?) -> Unit,
) {
    val activity = LocalActivity.current
    val haptic = LocalHapticFeedback.current

    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }

    HazeScaffold(
        title = stringResource(R.string.data_usage),
        scrollState = null,
        backAction = BackAction.None,
        extraPadding = LocalNavigationBarPadding.current,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val startPadding = paddingValues.calculateStartPadding(layoutDirection)
        val endPadding = paddingValues.calculateEndPadding(layoutDirection)
        val topPadding = paddingValues.calculateTopPadding()
        val bottomPadding = paddingValues.calculateBottomPadding()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = startPadding, end = endPadding),
        ) {
            Spacer(Modifier.height(topPadding))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    !uiState.permissionGranted -> DataUsageMessage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding),
                        iconRes = R.drawable.query_stats,
                        title = stringResource(R.string.data_usage_permission_title),
                        description = stringResource(R.string.data_usage_permission_description),
                        actionLabel = stringResource(R.string.grant),
                        actionIconRes = R.drawable.grant,
                        onAction = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            askUsagePermission(activity)
                        },
                    )
                    uiState.error -> DataUsageMessage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding),
                        iconRes = R.drawable.warning,
                        title = stringResource(R.string.data_usage_error_title),
                        description = stringResource(R.string.data_usage_error_description),
                        actionLabel = stringResource(R.string.retry),
                        actionIconRes = R.drawable.repeat,
                        onAction = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            refresh()
                        },
                    )
                    uiState.isEmpty -> DataUsageMessage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding),
                        iconRes = R.drawable.data_usage,
                        title = stringResource(R.string.data_usage_empty_title),
                        description = stringResource(R.string.data_usage_empty_description),
                    )
                    else -> DataUsageTable(
                        uiState = uiState,
                        bottomPadding = bottomPadding,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DataUsageMessage(
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    actionLabel: String? = null,
    @DrawableRes actionIconRes: Int? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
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
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Button(
                colors = ButtonDefaults.filledTonalButtonColors(),
                shape = MaterialTheme.shapes.large,
                onClick = onAction,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (actionIconRes != null) {
                        Icon(painterResource(actionIconRes), contentDescription = null)
                    }
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun DataUsageTable(
    uiState: DataUsageUiState,
    bottomPadding: Dp,
) {
    val metric = LocalSizeMetric.current
    val today = uiState.today ?: LocalDate.now()
    val loading = uiState.loading && uiState.dailyUsage.isEmpty()
    val dailyUsage = remember(uiState.dailyUsage, today, loading) {
        if (loading) {
            List(DATA_USAGE_DAILY_ROWS) { offset ->
                DailyDataUsage(date = today.minusDays(offset.toLong()))
            }
        } else {
            uiState.dailyUsage
        }
    }
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val tableWidth = maxOf(maxWidth, MinTableWidth)
        val scrollable = tableWidth > maxWidth

        Column(modifier = Modifier.fillMaxSize()) {
            TableScrollRow(scrollState, scrollable) {
                DataUsageHeaderRow(modifier = Modifier.width(tableWidth))
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(dailyUsage, key = { it.date.toEpochDay() }) { day ->
                    TableScrollRow(scrollState, scrollable) {
                        DataUsageRow(
                            day = day,
                            today = today,
                            metric = metric,
                            loading = loading,
                            modifier = Modifier.width(tableWidth),
                        )
                    }
                }
                item(key = "last_7_days") {
                    TableScrollRow(scrollState, scrollable) {
                        DataUsagePeriodRow(
                            label = stringResource(R.string.data_usage_last_7_days),
                            totals = uiState.last7Days,
                            metric = metric,
                            loading = loading,
                            modifier = Modifier.width(tableWidth),
                        )
                    }
                }
                item(key = "last_30_days") {
                    TableScrollRow(scrollState, scrollable) {
                        DataUsagePeriodRow(
                            label = stringResource(R.string.data_usage_last_30_days),
                            totals = uiState.last30Days,
                            metric = metric,
                            loading = loading,
                            modifier = Modifier.width(tableWidth),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            TableScrollRow(scrollState, scrollable) {
                DataUsageSummaryRow(
                    mobileBytes = uiState.thisMonth.mobileBytes,
                    wifiBytes = uiState.thisMonth.wifiBytes,
                    totalBytes = uiState.thisMonth.totalBytes,
                    metric = metric,
                    loading = loading,
                    modifier = Modifier.width(tableWidth),
                )
            }
            Spacer(Modifier.height(bottomPadding))
        }
    }
}

@Composable
private fun TableScrollRow(
    scrollState: androidx.compose.foundation.ScrollState,
    scrollable: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState, enabled = scrollable),
    ) {
        content()
    }
}

@Composable
private fun DataUsageHeaderRow(modifier: Modifier = Modifier) {
    val background = colorScheme.primary
    val contentColor = colorScheme.onPrimary
    val style = MaterialTheme.typography.titleSmall

    UsageTableRow(modifier = modifier) {
        UsageCell(
            modifier = Modifier.weight(DateWeight),
            text = stringResource(R.string.date),
            background = background,
            contentColor = contentColor,
            textAlign = TextAlign.Start,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = stringResource(R.string.data_usage_mobile),
            background = background,
            contentColor = contentColor,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = stringResource(R.string.data_usage_wifi),
            background = background,
            contentColor = contentColor,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = stringResource(R.string.data_usage_total),
            background = background,
            contentColor = contentColor,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DataUsageRow(
    day: DailyDataUsage,
    today: LocalDate,
    metric: Boolean,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.bodyMedium
    val dateText = formatDataUsageDate(
        date = day.date,
        today = today,
        todayLabel = stringResource(R.string.today),
    )

    UsageTableRow(modifier = modifier) {
        UsageCell(
            modifier = Modifier.weight(DateWeight),
            text = dateText,
            background = colorScheme.primaryContainer,
            contentColor = colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Start,
            style = style,
            fontWeight = FontWeight.Medium,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(day.mobileBytes, metric),
            background = colorScheme.surfaceContainerLow,
            contentColor = colorScheme.onSurface,
            textAlign = TextAlign.End,
            style = style,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(day.wifiBytes, metric),
            background = colorScheme.tertiaryContainer,
            contentColor = colorScheme.onTertiaryContainer,
            textAlign = TextAlign.End,
            style = style,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(day.totalBytes, metric),
            background = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun DataUsagePeriodRow(
    label: String,
    totals: UsageTotals,
    metric: Boolean,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.titleSmall

    UsageTableRow(modifier = modifier) {
        UsageCell(
            modifier = Modifier.weight(DateWeight),
            text = label,
            background = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Start,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(totals.mobileBytes, metric),
            background = colorScheme.surfaceContainerHigh,
            contentColor = colorScheme.onSurface,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(totals.wifiBytes, metric),
            background = colorScheme.tertiaryContainer,
            contentColor = colorScheme.onTertiaryContainer,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(totals.totalBytes, metric),
            background = colorScheme.secondaryContainer,
            contentColor = colorScheme.onSecondaryContainer,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DataUsageSummaryRow(
    mobileBytes: Long,
    wifiBytes: Long,
    totalBytes: Long,
    metric: Boolean,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.titleSmall

    UsageTableRow(modifier = modifier) {
        UsageCell(
            modifier = Modifier.weight(DateWeight),
            text = stringResource(R.string.this_month),
            background = colorScheme.primary,
            contentColor = colorScheme.onPrimary,
            textAlign = TextAlign.Start,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(mobileBytes, metric),
            background = colorScheme.surfaceContainerHighest,
            contentColor = colorScheme.onSurface,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(wifiBytes, metric),
            background = colorScheme.tertiary,
            contentColor = colorScheme.onTertiary,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
        UsageCell(
            modifier = Modifier.weight(NumericWeight),
            text = if (loading) LoadingValue else formatDataUsageSize(totalBytes, metric),
            background = colorScheme.secondary,
            contentColor = colorScheme.onSecondary,
            textAlign = TextAlign.End,
            style = style,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun UsageTableRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(RowHeight),
        horizontalArrangement = Arrangement.spacedBy(CellSpacing),
        content = content,
    )
}

@Composable
private fun UsageCell(
    modifier: Modifier = Modifier,
    text: String,
    background: Color,
    contentColor: Color,
    textAlign: TextAlign,
    style: androidx.compose.ui.text.TextStyle,
    fontWeight: FontWeight? = null,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .padding(horizontal = CellHorizontalPadding),
        contentAlignment = if (textAlign == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = style,
            fontWeight = fontWeight,
            fontSize = 13.sp,
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@PreviewLightDark
@Preview(name = "Widescreen", widthDp = 840, heightDp = 480)
@Composable
private fun DataUsagePreview() {
    val today = LocalDate.of(2026, 12, 31)
    val daily = (0 until DATA_USAGE_DAILY_ROWS).map { offset ->
        DailyDataUsage(
            date = today.minusDays(offset.toLong()),
            mobileBytes = if (offset % 5 == 2) 125_829_120L else 0L,
            wifiBytes = if (offset == 3) 0L else 4_026_531_840L - offset * 7_500_000L,
        )
    }
    AppTheme {
        DataUsage(
            uiState = DataUsageUiState(
                loading = false,
                dailyUsage = daily,
                today = today,
                last7Days = UsageTotals(mobileBytes = 125_829_120L, wifiBytes = 27_367_400_000L),
                last30Days = UsageTotals(mobileBytes = 754_974_720L, wifiBytes = 115_810_471_744L),
                thisMonth = UsageTotals(mobileBytes = 754_974_720L, wifiBytes = 120_000_000_000L),
            ),
            refresh = {},
            askUsagePermission = {},
        )
    }
}
