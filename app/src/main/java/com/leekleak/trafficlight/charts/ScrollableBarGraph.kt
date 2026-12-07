package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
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
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign

private val SelectorSnapSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMedium,
)

private val OffsetSnapSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

private fun CoroutineScope.snapSelectorTo(
    selector: Animatable<Float, *>,
    rawOffset: Float,
    barWidth: Float,
) {
    val target = (rawOffset / barWidth).toInt() * barWidth
    if (selector.targetValue != target) {
        launch {
            selector.animateTo(
                targetValue = target,
                initialVelocity = 200f,
                animationSpec = SelectorSnapSpring,
            )
        }
    }
}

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
    val model = remember(data, selectionMode, style, labels) {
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
                IntArray(data.size) { index ->
                    var start = index
                    while (start > 0 && !data[start].highlight) start--
                    start
                }
            } else {
                IntArray(0)
            },
            style = style,
            labels = labels,
            selectionMode = selectionMode,
        )
    }

    val barAnimation = remember(data.size) { List(data.size) { Animatable(0f) } }
    val barHeights = remember(data.size) { List(data.size) { Animatable(0f) } }

    var selectorOffset by remember { mutableFloatStateOf(0f) }
    val selectorOffsetSnapped = remember { Animatable(0f) }
    var selectorIndex by remember { mutableIntStateOf(data.size - 1) }

    // The canvas has 20dp of horizontal padding on each side.
    val canvasWidth = with(density) { (availableWidth - 40.dp).toPx() }
    val barSizePx = 32.dp.px
    val barWidth = remember(canvasWidth, barSizePx) {
        var barCount = (canvasWidth / barSizePx).roundToInt().coerceAtLeast(1)
        barCount += if (barCount % 2 == 0) 1 else 0
        canvasWidth / barCount
    }
    val offset = remember(canvasWidth) { Animatable(-barWidth * data.size + canvasWidth) }

    val selectorGoal = remember(canvasWidth, barWidth) {
        canvasWidth / 2 - (canvasWidth / 2) % barWidth
    }

    val cullingError = ScrollableBarCullingError.px
    val visibleRange by remember(data.size, barWidth, canvasWidth, cullingError) {
        derivedStateOf {
            val first = ceil((-cullingError - offset.value - barWidth) / barWidth)
                .toInt().coerceAtLeast(0)
            val last = floor((canvasWidth + cullingError - offset.value) / barWidth)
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

    val maxLabel = remember(currentMax, metric, labels) {
        val [maxValue, _, maxUnit] = DataSize(currentMax).toStringParts(metric = metric)
        labels.plain("$maxValue $maxUnit")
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

    LaunchedEffect(data.size, barWidth, canvasWidth, cullingError) {
        offset.snapTo(canvasWidth - barWidth * data.size)
        var previousRange = IntRange.EMPTY
        snapshotFlow { visibleRange }.collect { range ->
            for (i in range) {
                if (i !in previousRange && barAnimation[i].value == 0f) {
                    this@LaunchedEffect.launch { barAnimation[i].animateTo(1f) }
                }
            }
            for (i in previousRange) {
                val bar = barAnimation[i]
                if (i !in range && bar.value == 1f) bar.snapTo(0f)
            }
            previousRange = range
        }
    }

    val currentSelected by remember(data, barWidth, canvasWidth) {
        derivedStateOf {
            ((selectorOffsetSnapped.value - offset.value) / barWidth)
                .roundToInt()
                .coerceIn(0, data.lastIndex.coerceAtLeast(0))
        }
    }

    LaunchedEffect(canvasWidth) {
        selectorOffset = canvasWidth - 1f
        selectorOffsetSnapped.snapTo(selectorOffset - selectorOffset % barWidth)
    }
    LaunchedEffect(currentSelected) {
        if (abs(currentSelected - selectorIndex) == 1) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        selectorIndex = currentSelected
        onSelect(currentSelected)
    }

    val currentData by rememberUpdatedState(data)
    val currentCanvasWidth by rememberUpdatedState(canvasWidth)
    val currentBarWidth by rememberUpdatedState(barWidth)
    val currentSelectorGoal by rememberUpdatedState(selectorGoal)
    val currentOffset by rememberUpdatedState(offset)

    val scrollableState = rememberScrollableState { delta ->
        val data = currentData
        val canvasWidth = currentCanvasWidth
        val barWidth = currentBarWidth
        val offset = currentOffset
        if (offset.value !in (canvasWidth - barWidth * data.size)..0f) return@rememberScrollableState 0f
        var totalOffset = (offset.value + delta).coerceIn(canvasWidth - barWidth * data.size, 0f)
        var selectorOff = selectorOffset
        if (selectorOffset * delta.sign > currentSelectorGoal * delta.sign) {
            totalOffset = offset.value
            val threshold = (selectorOff - delta) * delta.sign < currentSelectorGoal * delta.sign
            selectorOff = if (!threshold) (selectorOff - delta) else currentSelectorGoal
        } else if (totalOffset != offset.value + delta) {
            totalOffset = offset.value
            selectorOff -= delta
        }

        selectorOffset = selectorOff.coerceIn(0f, canvasWidth - 1f) // A bit of a workaround to ensure the selector doesn't go too far
        scope.snapSelectorTo(selectorOffsetSnapped, selectorOffset, barWidth)

        scope.launch {
            offset.snapTo(totalOffset)
        }
        return@rememberScrollableState delta
    }

    val snapFlingBehavior = remember(canvasWidth, barWidth, data.size, selectorGoal) {
        object : FlingBehavior {
            val decaySpec = exponentialDecay<Float>()
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val targetValue = if (abs(initialVelocity) < 500) {
                    offset.value
                } else {
                    decaySpec.calculateTargetValue(
                        initialValue = offset.value,
                        initialVelocity = initialVelocity
                    )
                }
                val snappedTarget = ((targetValue / barWidth).roundToInt() * barWidth)
                    .coerceIn(-barWidth * data.size + canvasWidth, 0f)

                if (targetValue != offset.value && initialVelocity.sign == (selectorOffset - selectorGoal).sign) {
                    selectorOffset = selectorGoal
                    scope.snapSelectorTo(selectorOffsetSnapped, selectorGoal, barWidth)
                } else if (selectorOffset == selectorGoal || snappedTarget != targetValue - targetValue % barWidth) {
                    scope.launch {
                        offset.animateTo(
                            targetValue = snappedTarget,
                            initialVelocity = initialVelocity,
                            animationSpec = OffsetSnapSpring,
                        )
                    }
                }
                return 0f
            }
        }
    }

    Canvas(
        modifier = Modifier
            .padding(top = 24.dp, bottom = 14.dp, start = 20.dp, end = 20.dp)
            .height(180.dp)
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    scope.launch {
                        val data = currentData
                        val barWidth = currentBarWidth
                        val canvasWidth = currentCanvasWidth
                        val offset = currentOffset
                        val index = floor((tap.x - offset.value) / barWidth).toInt()
                        if (index !in data.indices) return@launch

                        val trueTargetValue = offset.targetValue +
                            (canvasWidth / 2 - index * barWidth - barWidth / 2)
                        val adjustedTargetValue =
                            trueTargetValue.coerceIn(canvasWidth - barWidth * data.size, 0f)
                        val overflow = trueTargetValue - adjustedTargetValue
                        selectorOffset = if (overflow != 0f) {
                            currentSelectorGoal - overflow + barWidth / 2
                        } else {
                            currentSelectorGoal
                        }
                        snapSelectorTo(selectorOffsetSnapped, selectorOffset, barWidth)
                        if (offset.targetValue != adjustedTargetValue) {
                            offset.animateTo(
                                targetValue = adjustedTargetValue,
                                initialVelocity = 200f,
                                animationSpec = OffsetSnapSpring,
                            )
                        }
                    }
                }
            }
            .scrollable(scrollableState, Orientation.Horizontal, flingBehavior = snapFlingBehavior)
    ) {
        drawScrollableBarGraph(
            model = model,
            heights = barHeights,
            stretch = barAnimation,
            maxLabel = maxLabel,
            selectedIndex = currentSelected,
            selectorOffset = selectorOffsetSnapped.value,
            xOffset = offset.value,
            xItemSpacing = barWidth,
        )
    }
}
