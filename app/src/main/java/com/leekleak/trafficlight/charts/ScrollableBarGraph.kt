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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.leekleak.core.charts.GraphTheme
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.ui.history.Timespan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

const val GOOD_BAR_SIZE = 92f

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

    val primaryColor = GraphTheme.primaryColor
    val secondaryColor = GraphTheme.secondaryColor
    val backgroundColor = GraphTheme.backgroundColor
    val onBackgroundColor = GraphTheme.onBackgroundColor
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val gridColor = GraphTheme.gridColor
    val cornerRadius = GraphTheme.cornerRadius

    val selectorRadiusPx = with(density) { 12.dp.toPx() }
    val selectorPath = remember(selectorRadiusPx) {
        RoundedPolygon(3, selectorRadiusPx).toPath().asComposePath()
    }
    val selectorBrush = remember(selectorRadiusPx, surfaceColor, primaryColor) {
        Brush.horizontalGradient(
            colors = listOf(surfaceColor, primaryColor),
            startX = 0f,
            endX = selectorRadiusPx,
        )
    }

    val graphStyle = ScrollableBarGraphStyle(
        gridColor = gridColor,
        backgroundColor = backgroundColor,
        onBackgroundColor = onBackgroundColor,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        selectorPath = selectorPath,
        selectorBrush = selectorBrush,
    )

    val barAnimation = remember(data.size) { List(data.size) { Animatable(0f) } }
    var selectorOffset by remember { mutableFloatStateOf(0f) }
    val selectorOffsetSnapped = remember { Animatable(0f) }

    // The canvas has 20dp of horizontal padding on each side.
    val canvasWidth = with(density) { (availableWidth - 40.dp).toPx() }
    val barWidth = remember(canvasWidth) {
        var barCount = (canvasWidth / GOOD_BAR_SIZE).roundToInt()
        barCount += if (barCount % 2 == 0) 1 else 0
        canvasWidth / barCount
    }
    val offset = remember(canvasWidth) { Animatable(-barWidth * data.size + canvasWidth) }

    LaunchedEffect(data.size, barWidth, canvasWidth) {
        val minOffset = canvasWidth - barWidth * data.size
        offset.snapTo(minOffset)
    }

    val selectorGoal = (canvasWidth)/2 - ((canvasWidth)/2) % barWidth

    val metric = LocalSizeMetric.current
    var currentMax by remember { mutableLongStateOf(data.maxOfOrNull { it.y1 + it.y2 } ?: 0L) }

    var selectorIndex by remember { mutableIntStateOf(data.size-1) }

    val animatedFractions1 = remember(data.size) { data.map { Animatable(0f) } }
    val animatedFractions2 = remember(data.size) { data.map { Animatable(0f) } }

    LaunchedEffect(data, currentMax) {
        data.forEachIndexed { index, item ->
            launch {
                animatedFractions1[index].animateTo(item.y1.toFloat() / currentMax.coerceAtLeast(1L), tween())
            }
            launch {
                animatedFractions2[index].animateTo(item.y2.toFloat() / currentMax.coerceAtLeast(1L), tween())
            }
        }
    }

    val currentSelected by remember(barWidth) {
        derivedStateOf {
            ((selectorOffsetSnapped.value - offset.value) / barWidth).roundToInt()
        }
    }

    LaunchedEffect(canvasWidth) {
        selectorOffset = canvasWidth - 1f
        selectorOffsetSnapped.snapTo(selectorOffset - selectorOffset % barWidth)
    }
    LaunchedEffect(currentSelected) {
        if (abs(currentSelected-selectorIndex) == 1) {
            if (selectorIndex in -1..data.size) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
        selectorIndex = currentSelected
        onSelect(currentSelected)
    }

    LaunchedEffect(selectorOffset) {
        if (selectorOffsetSnapped.targetValue != (selectorOffset/barWidth).toInt()*barWidth) {
            scope.launch {
                selectorOffsetSnapped.animateTo(
                    targetValue = (selectorOffset/barWidth).toInt()*barWidth,
                    initialVelocity = 200f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }
    }

    fun CoroutineScope.barAnimator(clickOffset: Float, index: Int) {
        val barOffset = index * barWidth
        if ((clickOffset - barOffset) in (0f..barWidth)) {
            launch {
                val trueTargetValue = offset.targetValue + (canvasWidth / 2 - barOffset - barWidth / 2)
                val adjustedTargetValue = trueTargetValue.coerceIn(canvasWidth - barWidth * data.size, 0f)
                val overflow = trueTargetValue - adjustedTargetValue
                selectorOffset = if (overflow != 0f) selectorGoal - overflow + barWidth / 2 else selectorGoal
                if (offset.targetValue != adjustedTargetValue) {
                    offset.animateTo(
                        targetValue = adjustedTargetValue,
                        initialVelocity = 200f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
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

        scope.launch {
            offset.snapTo(totalOffset)
        }
        return@rememberScrollableState delta
    }

    val snapFlingBehavior = object : FlingBehavior {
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
            val snappedTarget = ((targetValue / barWidth).roundToInt() * barWidth).coerceIn(-barWidth * data.size + canvasWidth, 0f)

            if (targetValue != offset.value && initialVelocity.sign == (selectorOffset - selectorGoal).sign) {
                selectorOffset = selectorGoal
            } else if (selectorOffset == selectorGoal || snappedTarget != targetValue - targetValue % barWidth) {
                scope.launch {
                    offset.animateTo(
                        targetValue = snappedTarget,
                        initialVelocity = initialVelocity,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
            return 0f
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
        val barGraphHelper = ScrollableBarGraphHelper(
            scope = this,
            data = data,
            stretch = barAnimation,
            y1Fractions = animatedFractions1,
            y2Fractions = animatedFractions2,
            xOffset = offset.value.toInt(),
            xItemSpacing = barWidth,
            maximum = currentMax,
            selectorOffset = selectorOffsetSnapped.value,
            style = graphStyle,
            padding = 0.5.dp.toPx(),
            onBarVisibilityChanged = { i, visible ->
                if (visible) scope.launch { barAnimation[i].animateTo(1f) }
                else scope.launch { barAnimation[i].snapTo(0f) }
            },
            onMaximumChange = { new -> currentMax = new },
            metric = metric,
            selectionMode = selectionMode
        )
        with(barGraphHelper) {
            drawBars(cornerRadius)
            drawGrid(textMeasurer)
        }
    }
}

