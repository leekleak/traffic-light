package com.leekleak.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun ToggleButton(
    modifier: Modifier = Modifier,
    text: String? = null,
    showBadge: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean,
    onSelect: () -> Unit,
    selectedColors: IconButtonColors? = null,
    unselectedColors: IconButtonColors? = null,
    icon: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val haptic = LocalHapticFeedback.current
    val press by interactionSource.collectIsPressedAsState()

    // Values grabbed from ShapeTokens
    val cornerRadius by animateDpAsState(
        targetValue = if (press || selected) 8.dp else 16.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    )

    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue =
            if (selected) selectedColors?.containerColor ?: colorScheme.primaryContainer
            else unselectedColors?.containerColor ?: colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
    )
    val contentColor by animateColorAsState(
        targetValue =
            if (selected) selectedColors?.contentColor ?: colorScheme.onPrimaryContainer
            else unselectedColors?.contentColor ?: colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
    )
    TextButton(
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(cornerRadius),
        interactionSource = interactionSource,
        onClick = {
            onSelect()
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
        }
    ) {
        @Composable
        fun content() {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let { it() }
                text?.let {
                    Text(
                        modifier = if (icon != null) Modifier.padding(start = 8.dp) else Modifier,
                        text = it,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showBadge) {
            BadgedBox({ Badge() }) {
                content()
            }
        } else content()
    }
}

fun ButtonGroupScope.iconToggleButton(
    text: String? = null,
    showBadge: Boolean = false,
    weight: Float? = null,
    enabled: Boolean = true,
    selected: Boolean,
    onSelect: () -> Unit,
    selectedColors: IconButtonColors? = null,
    unselectedColors: IconButtonColors? = null,
    icon: @Composable (() -> Unit)? = null
) {
    customItem(
        buttonGroupContent = {
            val source = remember { MutableInteractionSource() }
            ToggleButton(
                text = text,
                modifier = Modifier
                    .let { mod -> weight?.let { mod.weight(it) } ?: mod }
                    .animateWidth(source),
                showBadge = showBadge,
                enabled = enabled,
                selected = selected,
                onSelect = onSelect,
                selectedColors = selectedColors,
                unselectedColors = unselectedColors,
                icon = icon,
                interactionSource = source,
            )
        },
        menuContent = {}
    )
}
