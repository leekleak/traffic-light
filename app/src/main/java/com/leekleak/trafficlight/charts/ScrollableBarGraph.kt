package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.px
import com.leekleak.trafficlight.charts.model.ScrollableBarSource
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val CanvasHorizontalPadding = 20.dp
private val MinBarWidth = 32.dp

@Composable
fun ScrollableBarGraph(
    source: ScrollableBarSource,
    minBarWidth: Dp = MinBarWidth,
    initialSelectedIndex: Int = source.count - 1,
    bleed: PaddingValues = PaddingValues(),
    onSelect: (i: Int) -> Unit,
) {
    BoxWithConstraints {
        ScrollableBarGraphContent(
            source = source,
            minBarWidth = minBarWidth,
            initialSelectedIndex = initialSelectedIndex,
            bleed = bleed,
            onSelect = onSelect,
            availableWidth = maxWidth,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrollableBarGraphContent(
    source: ScrollableBarSource,
    minBarWidth: Dp,
    initialSelectedIndex: Int,
    bleed: PaddingValues,
    onSelect: (i: Int) -> Unit,
    availableWidth: Dp,
) {
    val count = source.count
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val metric = LocalSizeMetric.current
    val colorScheme = MaterialTheme.colorScheme
    val heightSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    val canvasWidth = remember(availableWidth, density) {
        with(density) { (availableWidth - (CanvasHorizontalPadding * 2)).toPx() }
    }
    val minBarWidthPx = minBarWidth.px
    val barWidth = remember(canvasWidth, minBarWidthPx, count) {
        var barCount = (canvasWidth / minBarWidthPx).roundToInt().coerceAtLeast(1)
        barCount += if ((barCount % 2) == 0) 1 else 0

        // Crashes if user tries to scroll when bars don't fill the screen,
        // but that seems like a very annoying and niche (prob only tablets) issue to model
        // extra behavior for, so better to just stretch the bars.
        val fitBarCount = minOf(barCount, count.coerceAtLeast(1))
        canvasWidth / fitBarCount
    }
    val layoutDirection = LocalLayoutDirection.current
    val cullLeft = (ScrollableBarCullingError + bleed.calculateLeftPadding(layoutDirection)).px
    val cullRight = (ScrollableBarCullingError + bleed.calculateRightPadding(layoutDirection)).px

    val selectorRadiusPx = with(density) { 8.dp.toPx() }
    val selectorPath = remember(selectorRadiusPx) {
        val selectorSize = selectorRadiusPx * 2f
        MaterialShapes.Triangle.toPath().asComposePath().apply {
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
    val model = remember(source, style) {
        ScrollableBarGraphRenderModel(
            source = source,
            months = (0 until count).mapNotNull { i ->
                source.meta(i).monthLabel?.let { MonthLabel(name = it, startIndex = i) }
            },
            style = style,
            labels = labels,
        )
    }

    val barHeights = remember(count) { List(count) { Animatable(0f) } }
    val barAnimation = remember(count) { List(count) { Animatable(0f) } }
    val state = remember(source, canvasWidth, barWidth, count) {
        ScrollableBarGraphState(
            scope = scope,
            canvasWidth = canvasWidth,
            barWidth = barWidth,
            barCount = count,
            heights = barHeights,
            stretch = barAnimation,
            initialIndex = initialSelectedIndex,
        )
    }

    val visibleRange by remember(state, cullLeft, cullRight) {
        derivedStateOf {
            val first = ceil((-cullLeft - state.offset.value - barWidth) / barWidth)
                .toInt().coerceAtLeast(0)
            val last = floor(((canvasWidth + cullRight) - state.offset.value) / barWidth)
                .toInt().coerceAtMost(count - 1)
            first..last
        }
    }

    LaunchedEffect(source, state) {
        snapshotFlow { visibleRange }.collect { range ->
            if (range.isEmpty()) return@collect
            val prefetch = range.last - range.first + 1
            source.request((range.first - prefetch)..(range.last + prefetch))
        }
    }

    val currentMax by remember(source, metric, barWidth, canvasWidth) {
        derivedStateOf {
            var absMaxY = 0L
            for (i in visibleRange) absMaxY = maxOf(absMaxY, source.value(i)?.total ?: 0L)
            if (absMaxY != 0L) DataSize(absMaxY).getComparisonValue(metric) else 0L
        }
    }

    val maxLabel by remember(source, metric, barWidth, canvasWidth, labels) {
        derivedStateOf {
            val [maxValue, _, maxUnit] = DataSize(currentMax).toStringParts(metric = metric)
            labels.plain("$maxValue $maxUnit")
        }
    }

    LaunchedEffect(source, state, metric) {
        snapshotFlow {
            val max = currentMax.coerceAtLeast(1L).toFloat()
            visibleRange to List(count) { i -> source.value(i)?.let { it.total / max } }
        }.collect { [range, targets] ->
            targets.forEachIndexed { index, target ->
                val bar = state.heights[index]
                when {
                    target == null -> if (bar.value != 0f || bar.targetValue != 0f) bar.snapTo(0f)
                    index in range -> if (bar.value != target && bar.targetValue != target) {
                        this@LaunchedEffect.launch { bar.animateTo(target, heightSpec) }
                    }
                    bar.value != target -> bar.snapTo(target)
                }
            }
        }
    }

    LaunchedEffect(state) {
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

    val currentSelected by remember(state) {
        derivedStateOf {
            ((state.selectorOffsetSnapped.value - state.offset.value) / barWidth)
                .roundToInt()
                .coerceIn(0, (count - 1).coerceAtLeast(0))
        }
    }

    var selectorIndex by remember(count) { mutableIntStateOf(count - 1) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    
    LaunchedEffect(source, state) {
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
            cullLeft = cullLeft,
            cullRight = cullRight,
        )
    }
}
