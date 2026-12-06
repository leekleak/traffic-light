package com.leekleak.trafficlight.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.components.ToggleButton
import com.leekleak.core.ui.components.iconToggleButton
import com.leekleak.core.util.getName
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun HourDaySelector(
    timespanStartDate: LocalDate,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
) {
    val days = remember(timespanStartDate) {
        val today = LocalDate.now()
        (0..ChronoUnit.DAYS.between(timespanStartDate, today)).map { timespanStartDate.plusDays(it) }
    }
    val months = remember(days) {
        buildList {
            var i = 0
            while (i < days.size) {
                val day = days[i]
                add(day.month.getName(TextStyle.FULL_STANDALONE) to i)
                i += day.lengthOfMonth() - day.dayOfMonth + 1
            }
        }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedDay, days) {
        val index = days.indexOf(selectedDay)
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.scrollToItem(index)
        }
    }

    Column(Modifier.padding(top = 4.dp)) {
        MonthLabels(
            months = months,
            dayCount = days.size,
            listState = listState,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(days, key = { it }) { day ->
                ToggleButton(
                    text = day.dayOfMonth.toString(),
                    selected = day == selectedDay,
                    onSelect = { onSelectDay(day) },
                    unselectedColors = historyToggleButtonUnselectedColors()
                )
            }
        }
    }
}

@Composable
internal fun TimespanSelector(
    selectedTimespan: Timespan,
    onSelectTimespan: (Timespan) -> Unit,
    modifier: Modifier = Modifier,
    showWeek: Boolean = true,
) {
    val unselectedColors = historyToggleButtonUnselectedColors()
    val monthText = stringResource(R.string.month)
    val weekText = stringResource(R.string.week)
    val dayText = stringResource(R.string.day)

    ButtonGroup(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        expandedRatio = 0.05f,
        overflowIndicator = {}
    ) {
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Month) },
            text = monthText,
            selected = selectedTimespan == Timespan.Month,
            weight = 1f,
            unselectedColors = unselectedColors
        )
        if (showWeek) {
            iconToggleButton(
                onSelect = { onSelectTimespan(Timespan.Week) },
                text = weekText,
                selected = selectedTimespan == Timespan.Week,
                weight = 1f,
                unselectedColors = unselectedColors
            )
        }
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Day) },
            text = dayText,
            selected = selectedTimespan == Timespan.Day,
            weight = 1f,
            unselectedColors = unselectedColors
        )
    }
}

@Composable
private fun MonthLabels(
    modifier: Modifier = Modifier,
    months: List<Pair<String, Int>>,
    dayCount: Int,
    listState: LazyListState,
    contentPadding: Dp = 8.dp,
) {
    Layout(
        content = {
            months.forEach { [name, _] ->
                Text(
                    text = name,
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        modifier = modifier.clipToBounds(),
        measurePolicy = { measurables, constraints ->
            val placeables = measurables.map {
                it.measure(Constraints(maxWidth = constraints.maxWidth))
            }
            val visible = listState.layoutInfo.visibleItemsInfo
            val firstVisible = visible.firstOrNull()?.index ?: -1
            val lastVisible = visible.lastOrNull()?.index ?: -1
            val monthPadding = 4.dp.toPx()
            val contentPaddingPx = contentPadding.toPx()

            var lastOffset = Float.MAX_VALUE
            val positions = arrayOfNulls<Int>(placeables.size)
            for (i in months.indices.reversed()) {
                val startIndex = months[i].second
                val endIndex = if (i + 1 < months.size) months[i + 1].second else dayCount
                if (startIndex > lastVisible || endIndex <= firstVisible) continue

                var x = contentPaddingPx + max(
                    0f,
                    visible.firstOrNull { it.index == startIndex }?.offset?.toFloat() ?: 0f,
                )
                val diffVsLast = x + placeables[i].width - lastOffset
                if (diffVsLast >= 0) x -= diffVsLast
                lastOffset = x - 6 * monthPadding
                positions[i] = x.roundToInt()
            }

            val width = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                placeables.maxOfOrNull { it.width } ?: 0
            }
            layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
                placeables.forEachIndexed { i, placeable ->
                    positions[i]?.let { placeable.place(it, 0) }
                }
            }
        },
    )
}

@Composable
fun historyToggleButtonUnselectedColors(): IconButtonColors {
    return IconButtonDefaults.iconButtonColors().copy(
        contentColor = colorScheme.onSurface,
        containerColor = colorScheme.surfaceContainerHighest
    )
}