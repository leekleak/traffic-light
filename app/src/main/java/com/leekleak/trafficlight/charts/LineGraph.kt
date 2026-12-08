package com.leekleak.trafficlight.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.historyItemFont
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.formatted
import com.leekleak.trafficlight.model.AppManager.Companion.removedApp
import kotlin.math.max

private val BarHeight = 36.dp
private val BarSpacing = 8.dp

@Composable
fun LineGraph(
    maximum: Long,
    data: Pair<Long?, Long?>,
    icon: @Composable () -> Unit,
) {
    val data1 = data.first
    val data2 = data.second

    when {
        data1 != null && data2 != null -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BarSpacing),
            ) {
                GraphSide(
                    usage = data1,
                    maximum = maximum,
                    mirrored = true,
                    barColor = colorScheme.primary,
                    onBarColor = colorScheme.onPrimary,
                    modifier = Modifier.weight(1f),
                )
                icon()
                GraphSide(
                    usage = data2,
                    maximum = maximum,
                    mirrored = false,
                    barColor = colorScheme.tertiary,
                    onBarColor = colorScheme.onTertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        data1 != null -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BarSpacing),
            ) {
                icon()
                GraphSide(
                    usage = data1,
                    maximum = maximum,
                    mirrored = false,
                    barColor = colorScheme.primary,
                    onBarColor = colorScheme.onPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        data2 != null -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BarSpacing),
            ) {
                icon()
                GraphSide(
                    usage = data2,
                    maximum = maximum,
                    mirrored = true,
                    barColor = colorScheme.tertiary,
                    onBarColor = colorScheme.onTertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        else -> Box(Modifier.fillMaxWidth().height(BarHeight))
    }
}

@Composable
private fun GraphSide(
    usage: Long,
    maximum: Long,
    mirrored: Boolean,
    barColor: Color,
    onBarColor: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val textStyle = remember { TextStyle(fontFamily = historyItemFont(), fontSize = 20.sp) }
    val onBackgroundColor = colorScheme.onBackground
    val text = DataSize(usage).formatted(extraPrecision = true)
    val textLayout = remember(text, textStyle) { textMeasurer.measure(text, textStyle) }

    BoxWithConstraints(modifier.height(BarHeight)) {
        val safeMax = max(maximum, 1).toFloat()
        val sideWidth = maxWidth
        val barWidth = sideWidth * (usage / safeMax)

        if (usage == 0L) {
            Box(Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = 6.dp)) {
                BarText(
                    textStyle = textStyle,
                    color = colorScheme.onBackground.copy(alpha = 0.5f),
                    text = text,
                    alignEnd = mirrored,
                )
            }
            return@BoxWithConstraints
        }

        Box(Modifier.fillMaxWidth().height(BarHeight)) {
            Box(
                Modifier
                    .align(if (mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                    .width(barWidth)
                    .height(BarHeight)
                    .clip(MaterialTheme.shapes.small)
                    .background(barColor)
            )
            Canvas(Modifier.fillMaxSize()) {
                val paddingRatio = 6.dp.toPx() / size.width
                val boundary = if (mirrored) {
                    (size.width - barWidth.toPx()) / size.width - paddingRatio
                } else {
                    barWidth.toPx() / size.width - paddingRatio
                }
                val brush = if (mirrored) {
                    Brush.horizontalGradient(
                        0f to onBackgroundColor,
                        boundary to onBackgroundColor,
                        boundary to onBarColor,
                        1f to onBarColor,
                        startX = 0f,
                        endX = size.width,
                    )
                } else {
                    Brush.horizontalGradient(
                        0f to onBarColor,
                        boundary to onBarColor,
                        boundary to onBackgroundColor,
                        1f to onBackgroundColor,
                        startX = 0f,
                        endX = size.width,
                    )
                }
                drawText(
                    textLayoutResult = textLayout,
                    topLeft = Offset(
                        if (mirrored) size.width - textLayout.size.width - 6.dp.toPx() else 6.dp.toPx(),
                        (size.height - textLayout.size.height) / 2f,
                    ),
                    brush = brush,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.BarText(
    textStyle: TextStyle,
    color: Color,
    text: String,
    alignEnd: Boolean,
) {
    Text(
        modifier = Modifier
            .padding(
                start = if (alignEnd) 0.dp else 6.dp,
            )
            .align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart),
        style = textStyle,
        color = color,
        text = text,
        softWrap = false
    )
}

@PreviewLightDark
@Composable
private fun LineGraphPreview() {
    AppTheme {
        Column(Modifier.background(colorScheme.background)) {
            LineGraph(
                maximum = 1_800_000_000L,
                data = Pair(1_800_000_000L, 320_000_000L),
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                data = Pair(240_000_000L, 90_000_000L),
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                data = Pair(96_000_000L, null),
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                data = Pair(null, 800_000_000L),
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                data = Pair(0L, 40_000_000L),
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
        }
    }
}
