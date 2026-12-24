package com.leekleak.trafficlight.charts

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.trafficlight.charts.model.ScrollableBarSource
import kotlin.math.max

internal val ScrollableBarCullingError = 64.dp

internal data class MonthLabel(
    val name: String,
    val startIndex: Int,
)

internal data class ScrollableBarGraphStyle(
    val gridColor: Color,
    val backgroundColor: Color,
    val onBackgroundColor: Color,
    val primaryColor: Color,
    val secondaryColor: Color,
    val selectorPath: Path,
)

internal class ScrollableBarGraphRenderModel(
    val source: ScrollableBarSource,
    val months: List<MonthLabel>,
    val style: ScrollableBarGraphStyle,
    val labels: ScrollableBarLabelCache,
)

internal class ScrollableBarLabelCache(private val textMeasurer: TextMeasurer) {
    private val plainLayouts = HashMap<String, TextLayoutResult>()
    private val underlinedLayouts = HashMap<String, TextLayoutResult>()

    fun plain(text: String): TextLayoutResult = plainLayouts.getOrPut(text) {
        textMeasurer.measure(AnnotatedString(text), LabelStyle)
    }

    fun underlined(text: String): TextLayoutResult = underlinedLayouts.getOrPut(text) {
        textMeasurer.measure(underlinedLabel(text), LabelStyle)
    }
}

private val LabelStyle = TextStyle(fontSize = 12.sp)
private val BarPadding = 0.5.dp
private val BarCornerRadius = 12.dp
private val TickLength = 3.dp
private val GridLineWidth = 1.dp
private val HighlightPillHeight = 16.sp
private val HighlightPillInset = 12.sp
private val HighlightPillCornerRadius = 8.dp
private val MonthPadding = 4.dp
private val MonthSpacing = 16.dp
private val MonthStripeWidth = 1.5.dp

internal fun DrawScope.drawScrollableBarGraph(
    model: ScrollableBarGraphRenderModel,
    state: ScrollableBarGraphState,
    maxLabel: TextLayoutResult,
    selectedIndex: Int,
    cullLeft: Float,
    cullRight: Float,
) {
    val source = model.source
    val count = source.count
    val labels = model.labels
    val style = model.style
    val months = model.months
    val barWidth = state.barWidth
    val xOffset = state.offset.value
    val gridHeight = size.height - 20.dp.toPx()
    val gridWidth = size.width - 36.dp.toPx()
    val barPadding = BarPadding.toPx()
    val cornerRadius = CornerRadius(BarCornerRadius.toPx())
    val lineWidth = GridLineWidth.toPx()

    fun drawBars() {
        val path1 = state.barPath1
        val path2 = state.barPath2
        path1.rewind()
        path2.rewind()

        for (i in 0 until count) {
            val x1 = (barWidth * i) + xOffset
            val x2 = x1 + barWidth
            if (x2 < -cullLeft || x1 > (size.width + cullRight)) continue

            val yOffset = state.heights[i].value * gridHeight
            if (yOffset < 1f) continue
            val value = source.value(i) ?: continue

            val rect = Rect(
                top = max(gridHeight - yOffset * state.stretch[i].value, 0f),
                left = x1 + barPadding,
                right = x2 - barPadding,
                bottom = gridHeight - barPadding,
            )
            val ratio = if (value.total != 0L) value.y1.toFloat() / value.total else 0f
            if (ratio != 0f) {
                path1.addRoundRect(
                    RoundRect(
                        rect = rect.copy(top = rect.bottom - (rect.height * ratio) + barPadding),
                        cornerRadius = cornerRadius,
                    ),
                )
            }
            if (ratio != 1f) {
                path2.addRoundRect(
                    RoundRect(
                        rect = rect.copy(bottom = rect.bottom - (rect.height * ratio) - barPadding),
                        cornerRadius = cornerRadius,
                    ),
                )
            }
        }

        drawPath(path1, style.primaryColor)
        drawPath(path2, style.secondaryColor)
    }

    fun drawGridLines() {
        translate(state.selectorOffsetSnapped.value + barWidth / 2, size.height + 16.dp.toPx()) {
            drawPath(path = style.selectorPath, color = style.primaryColor)
        }

        drawLine(
            start = Offset(0f, 0f),
            end = Offset(gridWidth, 0f),
            color = style.gridColor,
            strokeWidth = lineWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), -xOffset),
        )

        drawLine(
            start = Offset(xOffset, gridHeight),
            end = Offset(barWidth * count + xOffset, gridHeight),
            color = style.gridColor,
            strokeWidth = lineWidth,
        )

        val tickLength = TickLength.toPx()
        for (i in 0..count) {
            val x = (barWidth * i) + xOffset
            if (x < -cullLeft || x > size.width + cullRight) continue
            drawLine(
                start = Offset(x, gridHeight + tickLength),
                end = Offset(x, gridHeight - tickLength),
                color = style.gridColor,
                strokeWidth = lineWidth,
            )
        }
    }

    fun drawBarLabels() {
        val pillTop = size.height - HighlightPillInset.toPx()
        val pillSize = Size(barWidth, HighlightPillHeight.toPx())
        val pillCorner = CornerRadius(HighlightPillCornerRadius.toPx())

        for (i in 0 until count) {
            val x1 = (barWidth * i) + xOffset
            val x2 = x1 + barWidth
            if (x2 < -cullLeft || x1 > (size.width + cullRight)) continue

            val meta = source.meta(i)
            val label = meta.label ?: continue
            if (meta.highlight) {
                drawRoundRect(
                    color = style.onBackgroundColor,
                    topLeft = Offset(x1, pillTop),
                    size = pillSize,
                    cornerRadius = pillCorner,
                )
            }
            val result = if (i == selectedIndex) labels.underlined(label) else labels.plain(label)
            drawText(
                textLayoutResult = result,
                color = if (meta.highlight) style.backgroundColor else style.gridColor,
                topLeft = Offset(
                    barWidth * (i + 0.5f) + xOffset - result.size.width / 2f,
                    size.height - result.firstBaseline
                )
            )
        }
    }

    fun drawMonthLabels() {
        val monthPadding = MonthPadding.toPx()
        val monthSpacing = MonthSpacing.toPx()
        val monthStripeWidth = MonthStripeWidth.toPx()
        val monthLabelDrop = 1.dp.toPx()
        val monthLastOffsetPad = 6 * monthPadding
        var lastVisibility = 1
        var lastOffset = Float.MAX_VALUE
        for (i in months.indices.reversed()) {
            val (name, startIndex) = months[i]
            val result = labels.plain(name)
            val yOffset = (-result.size.height).toFloat() / 2f - monthLabelDrop

            val monthX = (barWidth * startIndex) + xOffset
            val monthVisible = if (monthX <= 0f) -1 else if (monthX >= size.width) 1 else 0
            val snap = lastVisibility != -1 && monthVisible == -1
            var labelX = if (snap && lastOffset != 0f) 0f else monthX

            val diffVsLast = labelX + result.size.width - lastOffset + monthSpacing
            if (diffVsLast >= 0) labelX -= diffVsLast

            lastVisibility = monthVisible
            lastOffset = labelX - monthLastOffsetPad

            drawLine(
                start = Offset(labelX - monthPadding, 0f),
                end = Offset(labelX + monthPadding + result.size.width, 0f),
                color = style.backgroundColor,
                alpha = 1f,
                strokeWidth = monthStripeWidth,
            )

            val overlapRatio = -(labelX - gridWidth) / result.size.width
            val textOffset = Offset(labelX, yOffset)
            if (overlapRatio in 0f..1f) {
                val textBrush = Brush.horizontalGradient(
                    0f to style.gridColor, overlapRatio - 0.1f to style.gridColor, overlapRatio to style.backgroundColor,
                    startX = 0f,
                    endX = result.size.width.toFloat(),
                )
                drawText(result, textBrush, textOffset)
            } else {
                val textColor = if (overlapRatio > 1f) style.gridColor else style.backgroundColor
                drawText(result, textColor, textOffset)
            }
        }
    }

    fun drawMaxLabel() {
        val inset = 4.sp.toPx()
        drawText(
            textLayoutResult = maxLabel,
            color = style.gridColor,
            topLeft = Offset(
                gridWidth + inset,
                inset - maxLabel.firstBaseline
            ),
        )
    }

    drawBars()
    drawGridLines()
    drawBarLabels()
    drawMonthLabels()
    drawMaxLabel()
}

private fun underlinedLabel(text: String): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(text) }
    }
