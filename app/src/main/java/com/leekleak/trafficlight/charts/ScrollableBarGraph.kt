package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.px
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.ui.history.Timespan
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val CanvasHorizontalPadding = 20.dp
private val MinBarWidth = 32.dp

@Composable
fun ScrollableBarGraph(
    data: List<ScrollableBarData>,
    selectionMode: Timespan = Timespan.Day,
    onSelect: (i: Int) -> Unit,
) {
    BoxWithConstraints {
        ScrollableBarGraphContent(
            data = data,
            selectionMode = selectionMode,
            onSelect = onSelect,
            availableWidth = maxWidth,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrollableBarGraphContent(
    data: List<ScrollableBarData>,
    selectionMode: Timespan,
    onSelect: (i: Int) -> Unit,
    availableWidth: Dp,
) {
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val metric = LocalSizeMetric.current
    val colorScheme = MaterialTheme.colorScheme

    val canvasWidth = remember(availableWidth, density) {
        with(density) { (availableWidth - (CanvasHorizontalPadding * 2)).toPx() }
    }
    val minBarWidthPx = MinBarWidth.px
    val barWidth = remember(canvasWidth, minBarWidthPx) {
        var barCount = (canvasWidth / minBarWidthPx).roundToInt().coerceAtLeast(1)
        barCount += if ((barCount % 2) == 0) 1 else 0
        canvasWidth / barCount
    }
    val cullingError = ScrollableBarCullingError.px

    val selectorRadiusPx = with(density) { 8.dp.toPx() }
    val selectorPath = remember(selectorRadiusPx) {
        val selectorSize = selectorRadiusPx * 2f
        MaterialShapes.Arrow.toPath().asComposePath().apply {
            transform(Matrix().apply { scale(selectorSize, selectorSize) })
            translate(-getBounds().center)
        }
    }

    val labels = remember(textMeasurer) { ScrollableBarLabelCache(textMeasurer) }
    val style = remember(colorScheme, selectorPath) {
        ScrollableBarGraphStyle(
            gridColor = colorScheme.onSurface.copy(alpha = 0.7f),
            backgroundColor = colorScheme.surface,
            onBackgroundColor = colorScheme.onSurface,
            primaryColor = colorScheme.primary,
            secondaryColor = colorScheme.tertiary,
            selectorPath = selectorPath,
        )
    }
    val model = remember(data, selectionMode, style) {
        ScrollableBarGraphRenderModel(
            data = data,
            ratios = FloatArray(data.size) { i ->
                val bar = data[i]
                if (bar.y1 + bar.y2 != 0L) bar.y1.toFloat() / (bar.y1 + bar.y2) else 0f
            },
            months = data.mapIndexedNotNull { i, bar ->
                bar.monthLabel?.let { MonthLabel(name = it, startIndex = i) }
            },
            weekStarts = if (selectionMode == Timespan.Week) {
                IntArray(data.size).also { starts ->
                    var start = 0
                    for (i in starts.indices) {
                        if (i > 0 && data[i].highlight) start = i
                        starts[i] = start
                    }
                }
            } else {
                IntArray(0)
            },
            style = style,
            labels = labels,
            selectionMode = selectionMode,
        )
    }

    val barHeights = remember(data.size) { List(data.size) { Animatable(0f) } }
    val barAnimation = remember(data.size) { List(data.size) { Animatable(0f) } }
    val state = remember(canvasWidth, barWidth, data.size) {
        ScrollableBarGraphState(
            scope = scope,
            canvasWidth = canvasWidth,
            barWidth = barWidth,
            barCount = data.size,
            heights = barHeights,
            stretch = barAnimation,
        )
    }

    val visibleRange by remember(data.size, barWidth, canvasWidth, cullingError) {
        derivedStateOf {
            val first = ceil((-cullingError - state.offset.value - barWidth) / barWidth)
                .toInt().coerceAtLeast(0)
            val last = floor(((canvasWidth + cullingError) - state.offset.value) / barWidth)
                .toInt().coerceAtMost(data.lastIndex)
            first..last
        }
    }

    val currentMax by remember(data, metric, barWidth, canvasWidth) {
        derivedStateOf {
            val absMaxY = visibleRange.maxOfOrNull { data[it].y1 + data[it].y2 } ?: 0L
            if (absMaxY != 0L) DataSize(absMaxY).getComparisonValue(metric) else 0L
        }
    }

    val maxLabel by remember(data, metric, barWidth, canvasWidth, labels) {
        derivedStateOf {
            val [maxValue, _, maxUnit] = DataSize(currentMax).toStringParts(metric = metric)
            labels.plain("$maxValue $maxUnit")
        }
    }

    LaunchedEffect(data, metric, barWidth, canvasWidth, cullingError) {
        snapshotFlow { currentMax to visibleRange }.collect { [max, range] ->
            data.forEachIndexed { index, item ->
                val target = (item.y1 + item.y2).toFloat() / max.coerceAtLeast(1L)
                val bar = barHeights[index]
                if (index in range) {
                    if (bar.value != target && bar.targetValue != target) {
                        this@LaunchedEffect.launch { bar.animateTo(target, tween()) }
                    }
                } else if (bar.value != target) {
                    bar.snapTo(target)
                }
            }
        }
    }

    LaunchedEffect(state) {
        state.resetSelector()
        var previousRange = IntRange.EMPTY
        snapshotFlow { visibleRange }.collect { range ->
            for (i in range) {
                if (i !in previousRange && state.stretch[i].value == 0f) {
                    scope.launch { state.stretch[i].animateTo(1f) }
                }
            }
            for (i in previousRange) {
                val bar = state.stretch[i]
                if (i !in range && bar.value == 1f) bar.snapTo(0f)
            }
            previousRange = range
        }
    }

    val currentSelected by remember(data, barWidth, canvasWidth) {
        derivedStateOf {
            ((state.selectorOffsetSnapped.value - state.offset.value) / barWidth)
                .roundToInt()
                .coerceIn(0, data.lastIndex.coerceAtLeast(0))
        }
    }

    var selectorIndex by remember(data.size) { mutableIntStateOf(data.size - 1) }
    val currentOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(data, barWidth, canvasWidth) {
        snapshotFlow { currentSelected }.collect {
            if (it != selectorIndex) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            selectorIndex = it
            currentOnSelect(it)
        }
    }

    val scrollableState = remember(state) {
        ScrollableState { delta -> state.onScroll(delta) }
    }

    val snapFlingBehavior = remember(state) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
                state.onFling(initialVelocity)
        }
    }

    Canvas(
        modifier = Modifier
            .padding(top = 24.dp, bottom = 14.dp, start = CanvasHorizontalPadding, end = CanvasHorizontalPadding)
            .height(180.dp)
            .fillMaxWidth()
            .pointerInput(state) {
                detectTapGestures { tap -> state.onSelectAt(tap.x) }
            }
            .scrollable(
                state = scrollableState,
                orientation = Orientation.Horizontal,
                flingBehavior = snapFlingBehavior,
            )
    ) {
        drawScrollableBarGraph(
            model = model,
            state = state,
            maxLabel = maxLabel,
            selectedIndex = currentSelected,
        )
    }
}
