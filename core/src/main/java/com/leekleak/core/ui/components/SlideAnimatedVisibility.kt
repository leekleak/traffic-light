package com.leekleak.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

@Composable
fun SlideAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val visibleState = remember { MutableTransitionState(visible) }.apply { targetState = visible }
    val motionScheme = MaterialTheme.motionScheme
    val slideSpec = motionScheme.defaultSpatialSpec<IntOffset>()
    val sizeSpec = motionScheme.defaultSpatialSpec<IntSize>()
    val fadeSpec = motionScheme.defaultEffectsSpec<Float>()
    val entrance = if (horizontal) {
        slideInHorizontally(slideSpec) + expandHorizontally(sizeSpec)
    } else {
        slideInVertically(slideSpec) + expandVertically(sizeSpec)
    }
    val exit = if (horizontal) {
        slideOutHorizontally(slideSpec) + shrinkHorizontally(sizeSpec)
    } else {
        slideOutVertically(slideSpec) + shrinkVertically(sizeSpec)
    }

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier.clip(MaterialTheme.shapes.small),
        enter = fadeIn(fadeSpec) + entrance,
        exit = fadeOut(fadeSpec) + exit,
        content = content
    )
}

@Composable
fun RowScope.WeightedSlideAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val weight by animateFloatAsState(if (visible) 1f else 0f)
    if (weight > 0.01f) {
        Box(modifier.weight(weight)) {
            SlideAnimatedVisibility(
                visible = visible,
                horizontal = horizontal,
                content = content
            )
        }
    }
}
