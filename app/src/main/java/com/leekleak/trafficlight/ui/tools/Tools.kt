@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.leekleak.trafficlight.ui.tools

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import androidx.navigation3.runtime.rememberNavBackStack
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.SpeedIconPreview
import com.leekleak.core.ui.navigation.LocalNavigationBarPadding
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.googleSansPlan
import com.leekleak.trafficlight.BuildConfig
import com.leekleak.trafficlight.ui.navigation.IperfScreenKey
import com.leekleak.trafficlight.ui.navigation.NotificationSettingsKey
import com.leekleak.trafficlight.ui.navigation.OverlaySettingsKey
import com.leekleak.trafficlight.ui.navigation.ToolsKey

private val ToolCardMinWidth = 152.dp
private val ToolGridSpacing = 4.dp
private val ToolCardHeight = 136.dp

internal class Tool(
    val title: String,
    val icon: @Composable () -> Unit,
    val decoration: RoundedPolygon,
    val onClick: () -> Unit,
)

@Composable
fun Tools(navigator: Navigator) {
    HazeScaffold(
        title = stringResource(R.string.tools),
        backAction = BackAction.None,
        extraPadding = LocalNavigationBarPadding.current,
        verticalArrangement = Arrangement.Top
    ) {
        CategoryTitleSmallText(stringResource(R.string.speed_tracking))
        ToolGrid(
            tools = listOf(
                Tool(
                    title = stringResource(R.string.notification),
                    icon = { SpeedIconPreview(modifier = Modifier.size(32.dp)) },
                    decoration = MaterialShapes.Cookie12Sided,
                    onClick = { navigator.goTo(NotificationSettingsKey) },
                ),
                Tool(
                    title = stringResource(R.string.overlay),
                    icon = { Icon(
                        modifier = Modifier.size(32.dp),
                        painter = painterResource(R.drawable.picture_in_picture),
                        contentDescription = null
                    ) },
                    decoration = MaterialShapes.Clover4Leaf,
                    onClick = { navigator.goTo(OverlaySettingsKey) },
                )
            )
        )
        if (BuildConfig.IPERF) {
            CategoryTitleSmallText(stringResource(R.string.reliability))
            ToolGrid(
                tools = listOf(
                    Tool(
                        title = stringResource(R.string.iperf3),
                        icon = {
                            Icon(
                                modifier = Modifier.size(32.dp),
                                painter = painterResource(R.drawable.speed),
                                contentDescription = null,
                            )
                        },
                        decoration = MaterialShapes.Burst,
                        onClick = { navigator.goTo(IperfScreenKey) },
                    )
                )
            )
        }
    }
}

@Composable
private fun ToolGrid(tools: List<Tool>) {
    BoxWithConstraints {
        val columns = ((maxWidth + ToolGridSpacing) / (ToolCardMinWidth + ToolGridSpacing))
            .toInt()
            .coerceAtLeast(1)
        val small = MaterialTheme.shapes.small
        val large = MaterialTheme.shapes.large

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ToolGridSpacing),
        ) {
            tools.chunked(columns).forEachIndexed { rowIndex, rowTools ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ToolGridSpacing),
                ) {
                    rowTools.forEachIndexed { columnIndex, tool ->
                        ToolCard(
                            modifier = Modifier.weight(1f),
                            shape = toolCardShape(
                                index = rowIndex * columns + columnIndex,
                                count = tools.size,
                                columns = columns,
                                small = small,
                                large = large,
                            ),
                            decoration = tool.decoration,
                            title = tool.title,
                            icon = tool.icon,
                            onClick = tool.onClick,
                        )
                    }
                    repeat(columns - rowTools.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun toolCardShape(
    index: Int,
    count: Int,
    columns: Int,
    small: CornerBasedShape,
    large: CornerBasedShape,
): Shape {
    val column = index % columns
    val hasStart = column > 0
    val hasEnd = column < columns - 1 && index + 1 < count
    val hasAbove = index >= columns
    val hasBelow = index + columns < count

    return small.copy(
        topStart = if (!hasAbove && !hasStart) large.topStart else small.topStart,
        topEnd = if (!hasAbove && !hasEnd) large.topEnd else small.topEnd,
        bottomEnd = if (!hasBelow && !hasEnd) large.bottomEnd else small.bottomEnd,
        bottomStart = if (!hasBelow && !hasStart) large.bottomStart else small.bottomStart,
    )
}

@Composable
private fun ToolCard(
    modifier: Modifier = Modifier,
    shape: Shape,
    decoration: RoundedPolygon,
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val font = remember { googleSansPlan() }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bouncy = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, bouncy)
    val rotation by animateFloatAsState(if (pressed) 45f else 0f, bouncy)

    Box(
        modifier = modifier
            .height(ToolCardHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(colorScheme.primaryContainer)
            .clickable(interactionSource = interactionSource, indication = ripple()) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-40).dp)
                .size(140.dp)
                .graphicsLayer { rotationZ = rotation }
                .clip(decoration.toShape())
                .background(colorScheme.primary.copy(alpha = 0.2f)),
        )
        CompositionLocalProvider(LocalContentColor provides colorScheme.onPrimaryContainer) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                icon()
                Text(
                    text = title,
                    fontFamily = font,
                    autoSize = TextAutoSize.StepBased(16.sp, 28.sp),
                    lineHeight = 28.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ToolsPreview() {
    val backStack = rememberNavBackStack(ToolsKey)
    val navigator = remember(backStack) { Navigator(backStack) }
    AppTheme {
        Tools(navigator)
    }
}
