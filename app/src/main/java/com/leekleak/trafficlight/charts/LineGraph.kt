package com.leekleak.trafficlight.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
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
private val TextPadding = 6.dp

@Composable
fun LineGraph(
    maximum: Long,
    usage1: Long?,
    usage2: Long?,
    icon: @Composable () -> Unit,
) {
    if (usage1 == null && usage2 == null) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarSpacing),
    ) {
        if (usage1 != null) {
            if (usage2 == null) icon()
            GraphSide(
                usage = usage1,
                maximum = maximum,
                mirrored = usage2 != null,
                barColor = colorScheme.primary,
                onBarColor = colorScheme.onPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        if (usage1 != null && usage2 != null) icon()
        if (usage2 != null) {
            GraphSide(
                usage = usage2,
                maximum = maximum,
                mirrored = usage1 == null,
                barColor = colorScheme.tertiary,
                onBarColor = colorScheme.onTertiary,
                modifier = Modifier.weight(1f),
            )
            if (usage1 == null) icon()
        }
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
    val text = DataSize(usage).formatted(extraPrecision = true)
    val shape = MaterialTheme.shapes.small
    val textColor = if (usage == 0L) {
        colorScheme.onBackground.copy(alpha = 0.5f)
    } else {
        colorScheme.onBackground
    }

    Spacer(
        modifier
            .fillMaxWidth()
            .height(BarHeight)
            .drawWithCache {
                val textLayout = textMeasurer.measure(text, textStyle)
                val padding = TextPadding.toPx()
                val textTopLeft = Offset(
                    if (mirrored) size.width - textLayout.size.width - padding else padding,
                    (size.height - textLayout.size.height) / 2f,
                )
                val barWidth = size.width * (usage / max(maximum, 1).toFloat())
                val barPath = Path().apply {
                    addOutline(shape.createOutline(Size(barWidth, size.height), layoutDirection, this@drawWithCache))
                    if (mirrored) translate(Offset(size.width - barWidth, 0f))
                }

                onDrawBehind {
                    if (usage == 0L) {
                        drawText(textLayout, textColor, textTopLeft)
                        return@onDrawBehind
                    }
                    drawPath(barPath, barColor)
                    clipPath(barPath, ClipOp.Difference) {
                        drawText(textLayout, textColor, textTopLeft)
                    }
                    clipPath(barPath) {
                        drawText(textLayout, onBarColor, textTopLeft)
                    }
                }
            }
    )
}

@PreviewLightDark
@Composable
private fun LineGraphPreview() {
    AppTheme {
        Column(Modifier.background(colorScheme.background)) {
            LineGraph(
                maximum = 1_800_000_000L,
                usage1 = 1_800_000_000L,
                usage2 = 320_000_000L,
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                usage1 = 240_000_000L,
                usage2 = 90_000_000L,
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                usage1 = 96_000_000L,
                usage2 = null,
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                usage1 = null,
                usage2 = 800_000_000L,
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
            LineGraph(
                maximum = 1_800_000_000L,
                usage1 = 0L,
                usage2 = 40_000_000L,
                icon = { removedApp.GetIcon(Modifier.size(32.dp)) },
            )
        }
    }
}
