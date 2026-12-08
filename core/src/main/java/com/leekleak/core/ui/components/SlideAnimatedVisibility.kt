package com.leekleak.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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

@Composable
fun SlideAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val visibleState = remember { MutableTransitionState(visible) }.apply { targetState = visible }
    val entrance = if (horizontal) slideInHorizontally() + expandHorizontally() else slideInVertically() + expandVertically()
    val exit = if (horizontal) slideOutHorizontally() + shrinkHorizontally() else slideOutVertically() + shrinkVertically()

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier.clip(MaterialTheme.shapes.medium),
        enter = fadeIn(tween()) + entrance,
        exit = fadeOut(tween()) + exit,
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
