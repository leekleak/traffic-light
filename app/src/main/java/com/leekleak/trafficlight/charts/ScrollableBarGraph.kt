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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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

private const val GOOD_BAR_SIZE = 92f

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

    val cornerRadius = CornerRadius(12.dp.px)

    val selectorRadiusPx = with(density) { 8.dp.toPx() }
    val selectorPath = remember(selectorRadiusPx) {
        val selectorSize = selectorRadiusPx * 2f
        MaterialShapes.Arrow.toPath().asComposePath().apply {
            transform(Matrix().apply { scale(selectorSize, selectorSize) })
            translate(-getBounds().center)
        }
    }

    val graphStyle = remember(colorScheme, selectorPath) {
        ScrollableBarGraphStyle(
            gridColor = colorScheme.onSurface.copy(alpha = 0.7f),
            backgroundColor = colorScheme.surface,
            onBackgroundColor = colorScheme.onSurface,
            primaryColor = colorScheme.primary,
            secondaryColor = colorScheme.tertiary,
            selectorPath = selectorPath,
        )
    }

    val barAnimation = remember(data.size) { List(data.size) { Animatable(0f) } }
    val barHeights = remember(data.size) { List(data.size) { Animatable(0f) } }
    val ratios = remember(data) {
        data.map { bar ->
            if (bar.y1 + bar.y2 != 0L) bar.y1.toFloat() / (bar.y1 + bar.y2) else 0f
        }
    }
    val months = remember(data) {
        data.mapIndexedNotNull { i, bar ->
            bar.monthLabel?.let { MonthLabel(name = it, startIndex = i) }
        }
    }

    var selectorOffset by remember { mutableFloatStateOf(0f) }
    val selectorOffsetSnapped = remember { Animatable(0f) }
    var selectorIndex by remember { mutableIntStateOf(data.size - 1) }

    // The canvas has 20dp of horizontal padding on each side.
    val canvasWidth = with(density) { (availableWidth - 40.dp).toPx() }
    val barWidth = remember(canvasWidth) {
        var barCount = (canvasWidth / GOOD_BAR_SIZE).roundToInt()
        barCount += if (barCount % 2 == 0) 1 else 0
        canvasWidth / barCount
    }
    val offset = remember(canvasWidth) { Animatable(-barWidth * data.size + canvasWidth) }

    LaunchedEffect(data.size, barWidth, canvasWidth) {
        offset.snapTo(canvasWidth - barWidth * data.size)
    }

    val selectorGoal = remember(canvasWidth, barWidth) {
        canvasWidth / 2 - (canvasWidth / 2) % barWidth
    }
    
    val visibilityError = 64.dp.px
    val visibleRange by remember(data.size, barWidth, canvasWidth) {
        derivedStateOf {
            val first = ceil((-visibilityError - offset.value - barWidth) / barWidth)
                .toInt().coerceAtLeast(0)
            val last = floor((canvasWidth + visibilityError - offset.value) / barWidth)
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

    LaunchedEffect(data, currentMax) {
        data.forEachIndexed { index, item ->
            launch {
                barHeights[index].animateTo(
                    (item.y1 + item.y2).toFloat() / currentMax.coerceAtLeast(1L),
                    tween(),
                )
            }
        }
    }

    LaunchedEffect(data.size, barWidth, canvasWidth) {
        val effectScope = this
        snapshotFlow { visibleRange }.collect { range ->
            for (i in data.indices) {
                val bar = barAnimation[i]
                if (i in range) {
                    if (bar.value == 0f) effectScope.launch { bar.animateTo(1f) }
                } else if (bar.value == 1f) {
                    bar.snapTo(0f)
                }
            }
        }
    }

    val currentSelected by remember(barWidth, canvasWidth) {
        derivedStateOf {
            ((selectorOffsetSnapped.value - offset.value) / barWidth).roundToInt()
        }
    }

    LaunchedEffect(canvasWidth) {
        selectorOffset = canvasWidth - 1f
        selectorOffsetSnapped.snapTo(selectorOffset - selectorOffset % barWidth)
    }
    LaunchedEffect(currentSelected) {
        if (abs(currentSelected - selectorIndex) == 1) {
            if (selectorIndex in -1..data.size) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
        selectorIndex = currentSelected
        onSelect(currentSelected)
    }

    fun CoroutineScope.barAnimator(clickOffset: Float, index: Int) {
        val barOffset = index * barWidth
        if ((clickOffset - barOffset) in (0f..barWidth)) {
            launch {
                val trueTargetValue = offset.targetValue + (canvasWidth / 2 - barOffset - barWidth / 2)
                val adjustedTargetValue = trueTargetValue.coerceIn(canvasWidth - barWidth * data.size, 0f)
                val overflow = trueTargetValue - adjustedTargetValue
                selectorOffset = if (overflow != 0f) selectorGoal - overflow + barWidth / 2 else selectorGoal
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

    val scrollableState = rememberScrollableState { delta ->
        if (offset.value !in (canvasWidth - barWidth * data.size)..0f) return@rememberScrollableState 0f
        var totalOffset = (offset.value + delta).coerceIn(canvasWidth - barWidth * data.size, 0f)
        var selectorOff = selectorOffset
        if (selectorOffset * delta.sign > selectorGoal * delta.sign) {
            totalOffset = offset.value
            val threshold = (selectorOff - delta) * delta.sign < selectorGoal * delta.sign
            selectorOff = if (!threshold) (selectorOff - delta) else selectorGoal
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
                detectTapGestures { offset ->
                    scope.launch {
                        for (i in data.indices) { barAnimator(offset.x, i) }
                    }
                }
            }
            .scrollable(scrollableState, Orientation.Horizontal, flingBehavior = snapFlingBehavior)
    ) {
        drawScrollableBarGraph(
            textMeasurer = textMeasurer,
            data = data,
            months = months,
            ratios = ratios,
            heights = barHeights,
            stretch = barAnimation,
            maximum = currentMax,
            selectedIndex = currentSelected,
            selectorOffset = selectorOffsetSnapped.value,
            xOffset = offset.value,
            xItemSpacing = barWidth,
            padding = 0.5.dp.toPx(),
            cornerRadius = cornerRadius,
            style = graphStyle,
            metric = metric,
            selectionMode = selectionMode,
        )
    }
}
