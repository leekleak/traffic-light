package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.core.util.DataSize
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.ui.history.Timespan
import kotlin.math.max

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

private val LabelStyle = TextStyle(fontSize = 12.sp)

internal fun DrawScope.drawScrollableBarGraph(
    textMeasurer: TextMeasurer,
    data: List<ScrollableBarData>,
    months: List<MonthLabel>,
    ratios: List<Float>,
    heights: List<Animatable<Float, *>>,
    stretch: List<Animatable<Float, *>>,
    maximum: Long,
    selectedIndex: Int,
    selectorOffset: Float,
    xOffset: Float,
    xItemSpacing: Float,
    padding: Float,
    cornerRadius: CornerRadius,
    style: ScrollableBarGraphStyle,
    metric: Boolean,
    selectionMode: Timespan,
) {
    val gridHeight = size.height - 20.dp.toPx()
    val gridWidth = size.width - 36.dp.toPx()
    val error = 64.dp.toPx()

    fun drawBars() {
        val path1 = Path()
        val path2 = Path()

        for (i in data.indices) {
            val x1 = (xItemSpacing * i) + xOffset
            val x2 = x1 + xItemSpacing
            if (x2 < -error || x1 > (size.width + error)) continue

            val yOffset = heights[i].value * gridHeight
            if (yOffset < 1f) continue

            val rect = Rect(
                top = max(gridHeight - yOffset * stretch[i].value, 0f),
                left = x1 + padding,
                right = x2 - padding,
                bottom = gridHeight - padding,
            )
            val ratio = ratios[i]
            if (ratio != 0f) {
                path1.addRoundRect(
                    RoundRect(
                        rect = rect.copy(top = rect.bottom - (rect.height * ratio) + padding),
                        cornerRadius = cornerRadius,
                    ),
                )
            }
            if (ratio != 1f) {
                path2.addRoundRect(
                    RoundRect(
                        rect = rect.copy(bottom = rect.bottom - (rect.height * ratio) - padding),
                        cornerRadius = cornerRadius,
                    ),
                )
            }
        }

        drawPath(path1, style.primaryColor)
        drawPath(path2, style.secondaryColor)
    }

    fun drawGridLines() {
        translate(selectorOffset + xItemSpacing / 2, size.height + 16.dp.toPx()) {
            drawPath(path = style.selectorPath, color = style.primaryColor)
        }

        drawLine(
            start = Offset(0f, 0f),
            end = Offset(gridWidth, 0f),
            color = style.gridColor,
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), -xOffset),
        )

        drawLine(
            start = Offset(xOffset, gridHeight),
            end = Offset(xItemSpacing * data.size + xOffset, gridHeight),
            color = style.gridColor,
            strokeWidth = 1.dp.toPx(),
        )

        for (i in 0..data.size) {
            val x = (xItemSpacing * i) + xOffset
            val yStart = gridHeight + if (i == 0 || i == data.size) 12 else 6
            val yEnd = gridHeight - if (i == 0 || i == data.size) 12 else 6
            drawLine(
                start = Offset(x, yStart),
                end = Offset(x, yEnd),
                color = style.gridColor,
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

    fun drawBarLabels() {
        val weekRange = if (selectionMode == Timespan.Week) selectedWeekRange(data, selectedIndex) else null

        for (i in data.indices) {
            val x1 = (xItemSpacing * i) + xOffset
            val x2 = x1 + xItemSpacing
            if (x2 < -error || x1 > (size.width + error)) continue

            val label = data[i].label ?: continue
            if (data[i].highlight) {
                drawRoundRect(
                    color = style.onBackgroundColor,
                    topLeft = Offset(x1, size.height - 12.sp.toPx()),
                    size = Size(xItemSpacing, 16.sp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
            }
            val underlined = when (selectionMode) {
                Timespan.Day -> i == selectedIndex
                Timespan.Week -> weekRange != null && i in weekRange
                Timespan.Month -> false
            }
            val result = textMeasurer.measure(underlinedLabel(label, underlined), LabelStyle)
            drawText(
                textLayoutResult = result,
                color = if (data[i].highlight) style.backgroundColor else style.gridColor,
                topLeft = Offset(
                    xItemSpacing * (i + 0.5f) + xOffset - result.size.width / 2f,
                    size.height - result.firstBaseline
                )
            )
        }
    }

    fun drawMonthLabels() {
        val monthPadding = 4.dp.toPx()
        var lastVisibility = 1
        var lastOffset = Float.MAX_VALUE
        for (i in months.indices.reversed()) {
            val (name, startIndex) = months[i]
            val monthEndIndex = if (i == months.lastIndex) data.size else months[i + 1].startIndex
            val result = textMeasurer.measure(
                underlinedLabel(
                    name,
                    selectionMode == Timespan.Month && selectedIndex in startIndex until monthEndIndex
                ),
                LabelStyle
            )
            val yOffset = (-result.size.height).toFloat() / 2f - 1.dp.toPx()

            val monthX = (xItemSpacing * startIndex) + xOffset
            val monthVisible = if (monthX <= 0f) -1 else if (monthX >= size.width) 1 else 0
            val snap = lastVisibility != -1 && monthVisible == -1
            var labelX = if (snap && lastOffset != 0f) 0f else monthX

            val diffVsLast = labelX + result.size.width - lastOffset + 16.dp.toPx()
            if (diffVsLast >= 0) labelX -= diffVsLast

            lastVisibility = monthVisible
            lastOffset = labelX - 6 * monthPadding

            drawLine(
                start = Offset(labelX - monthPadding, 0f),
                end = Offset(labelX + monthPadding + result.size.width, 0f),
                color = style.backgroundColor,
                alpha = 1f,
                strokeWidth = 1.5.dp.toPx(),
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
        val [maxValue, _, maxUnit] = DataSize(maximum).toStringParts(metric = metric)
        val maxLabel = textMeasurer.measure(
            AnnotatedString("$maxValue $maxUnit"),
            LabelStyle
        )
        drawText(
            textLayoutResult = maxLabel,
            color = style.gridColor,
            topLeft = Offset(
                gridWidth + 4.sp.toPx(),
                4.sp.toPx() - maxLabel.firstBaseline
            ),
        )
    }

    drawBars()
    drawGridLines()
    drawBarLabels()
    drawMonthLabels()
    drawMaxLabel()
}

private fun selectedWeekRange(data: List<ScrollableBarData>, selectedIndex: Int): IntRange {
    if (data.isEmpty()) return IntRange.EMPTY
    val selected = selectedIndex.coerceIn(0, data.lastIndex)
    var start = selected
    while (start > 0 && !data[start].highlight) start--
    return if (data[start].highlight) start..minOf(start + 6, data.lastIndex) else selected..selected
}

private fun underlinedLabel(text: String, underlined: Boolean): AnnotatedString =
    if (underlined) {
        buildAnnotatedString {
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(text) }
        }
    } else {
        AnnotatedString(text)
    }
