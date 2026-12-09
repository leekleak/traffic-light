package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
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

private val FlingDecaySpec = exponentialDecay<Float>()

internal class ScrollableBarGraphState(
    private val scope: CoroutineScope,
    val canvasWidth: Float,
    val barWidth: Float,
    val barCount: Int,
    val heights: List<Animatable<Float, *>>,
    val stretch: List<Animatable<Float, *>>,
    initialIndex: Int,
) {
    val minOffset: Float get() = (canvasWidth - (barWidth * barCount)).coerceAtMost(0f)
    val selectorGoal = (canvasWidth / 2) - ((canvasWidth / 2) % barWidth)
    private val initialPosition = positionFor(initialIndex.coerceIn(0, (barCount - 1).coerceAtLeast(0)))
    val offset = Animatable(initialPosition.first)
    var selectorOffset by mutableFloatStateOf(initialPosition.second)
        private set
    val selectorOffsetSnapped = Animatable(snapped(initialPosition.second))
    val barPath1 = Path()
    val barPath2 = Path()

    private fun snapped(rawOffset: Float) = (rawOffset / barWidth).toInt() * barWidth

    private fun positionFor(index: Int): Pair<Float, Float> {
        val trueOffset = canvasWidth / 2 - index * barWidth - barWidth / 2
        val offset = trueOffset.coerceIn(minOffset, 0f)
        val selector = if (offset != trueOffset) {
            index * barWidth + offset + barWidth / 2
        } else {
            selectorGoal
        }
        return offset to selector.coerceIn(0f, canvasWidth - 1f)
    }

    fun snapSelector(rawOffset: Float) {
        val target = snapped(rawOffset)
        if (selectorOffsetSnapped.targetValue != target) {
            scope.launch {
                selectorOffsetSnapped.animateTo(
                    targetValue = target,
                    initialVelocity = 200f,
                    animationSpec = SelectorSnapSpring,
                )
            }
        }
    }

    fun onScroll(delta: Float): Float {
        if (offset.value !in minOffset..0f) return 0f
        var totalOffset = (offset.value + delta).coerceIn(minOffset, 0f)
        var selector = selectorOffset
        if (selectorOffset * delta.sign > selectorGoal * delta.sign) {
            totalOffset = offset.value
            val threshold = (selector - delta) * delta.sign < selectorGoal * delta.sign
            selector = if (!threshold) (selector - delta) else selectorGoal
        } else if (totalOffset != offset.value + delta) {
            totalOffset = offset.value
            selector -= delta
        }

        // Workaround to keep the selector from drifting past the canvas edge
        selectorOffset = selector.coerceIn(0f, canvasWidth - 1f)
        snapSelector(selectorOffset)

        scope.launch {
            offset.snapTo(totalOffset)
        }
        return delta
    }

    fun onFling(initialVelocity: Float): Float {
        val targetValue = if (abs(initialVelocity) < 500f) {
            offset.value
        } else {
            FlingDecaySpec.calculateTargetValue(
                initialValue = offset.value,
                initialVelocity = initialVelocity,
            )
        }
        val snappedTarget = ((targetValue / barWidth).roundToInt() * barWidth).coerceIn(minOffset, 0f)

        if (targetValue != offset.value && initialVelocity.sign == (selectorOffset - selectorGoal).sign) {
            selectorOffset = selectorGoal
            snapSelector(selectorGoal)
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

    fun onSelectAt(x: Float) {
        val index = floor((x - offset.value) / barWidth).toInt()
        if (index !in 0 until barCount) return

        val [adjustedTargetValue, selector] = positionFor(index)
        selectorOffset = selector
        snapSelector(selectorOffset)
        if (offset.targetValue != adjustedTargetValue) {
            scope.launch {
                offset.animateTo(
                    targetValue = adjustedTargetValue,
                    initialVelocity = 200f,
                    animationSpec = OffsetSnapSpring,
                )
            }
        }
    }
}
