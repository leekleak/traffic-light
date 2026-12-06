package com.leekleak.trafficlight.charts

import android.graphics.Paint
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.core.util.DataSize
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.ui.history.Timespan
import kotlin.math.max
import kotlin.math.roundToInt

internal data class ScrollableBarGraphMetrics(
    val gridHeight: Float,
    val gridWidth: Float,
    val rectList: List<DoubleBar>,
    val monthList: List<MonthObject>
)

internal data class DoubleBar (
    val rect: Rect,
    val ratio: Float,
)

internal data class MonthObject (
    val name: String,
    val xOffset: Float,
    val visible: Int, // -1 off to the left, 0 visible, 1 off to the right
    val startIndex: Int
)

internal class ScrollableBarGraphHelper(
    private val scope: DrawScope,
    private val data: List<ScrollableBarData>,
    private val stretch: List<Animatable<Float, *>>,
    private val y1Fractions: List<Animatable<Float, *>>,
    private val y2Fractions: List<Animatable<Float, *>>,
    private val xOffset: Int = 0,
    private val xItemSpacing: Float = 30f,
    private val maximum: Long,
    private val selectorOffset: Float = -1f,
    private val selectorPath: Path,
    private val selectorBrush: Brush,
    private val gridColor: Color,
    private val backgroundColor: Color,
    private val onBackgroundColor: Color,
    private val primaryColor: Color,
    private val secondaryColor: Color,
    private val padding: Float,
    private val onBarVisibilityChanged: (i: Int, visible: Boolean) -> Unit,
    private val onMaximumChange: (maximum: Long) -> Unit,
    private val metric: Boolean = false,
    private val selectionMode: Timespan = Timespan.Day,
) {
    private val visibleIndices = mutableListOf<Int>()
    private val selectedIndex = ((selectorOffset - xOffset) / xItemSpacing).roundToInt()
    internal val metrics = scope.buildMetrics()

    private val selectedWeekRange: IntRange by lazy {
        if (data.isEmpty()) {
            IntRange.EMPTY
        } else {
            val selected = selectedIndex.coerceIn(0, data.lastIndex)
            var start = selected
            while (start > 0 && !data[start].highlight) start--
            if (data[start].highlight) start..minOf(start + 6, data.lastIndex) else selected..selected
        }
    }

    private fun isDayLabelUnderlined(i: Int): Boolean = when (selectionMode) {
        Timespan.Day -> i == selectedIndex
        Timespan.Week -> i in selectedWeekRange
        Timespan.Month -> false
    }

    private fun DrawScope.textPaint(): Paint = Paint().apply {
        textAlign = Paint.Align.CENTER
        textSize = 12.sp.toPx()
    }

    private fun DrawScope.buildMetrics(): ScrollableBarGraphMetrics {
        val yAxisPadding: Dp = 36.dp
        val paddingBottom: Dp = 20.dp

        val gridHeight = size.height - paddingBottom.toPx()
        val gridWidth = size.width - yAxisPadding.toPx()

        val rectList = mutableListOf<DoubleBar>()
        val monthList = mutableListOf<MonthObject>()
        val error = 64.dp.toPx()

        for (i in data.indices) {
            val x1 = xItemSpacing * i + xOffset
            val x2 = x1 + xItemSpacing

            data[i].monthLabel?.let {
                monthList.add(
                    MonthObject(
                        name = it,
                        xOffset = x1,
                        visible = if (x1 <= 0f) -1 else if (x1 >= size.width) 1 else 0,
                        startIndex = i
                    )
                )
            }

            if (x2 < -error || x1 > size.width + error) {
                if (stretch[i].value == 1f) onBarVisibilityChanged(i, false)
                continue
            }

            visibleIndices.add(i)
            if (stretch[i].value == 0f) onBarVisibilityChanged(i, true)

            val y1f = y1Fractions[i].value
            val y2f = y2Fractions[i].value
            val yOffset = (y1f + y2f) * gridHeight
            if (yOffset < 1f) continue

            val ratio = if (y1f + y2f != 0f) y1f / (y1f + y2f) else 0f

            rectList.add(
                DoubleBar(
                    Rect(
                        top = max(gridHeight - yOffset * stretch[i].value, 0f),
                        left = x1 + padding,
                        right = x2 - padding,
                        bottom = gridHeight - padding
                    ),
                    ratio = ratio
                )
            )
        }

        val absMaxY = visibleIndices.maxOfOrNull { data[it].y1 + data[it].y2 } ?: 0L
        if (absMaxY != 0L) {
            val roundedMaxY = DataSize(absMaxY).getComparisonValue(metric)
            if (maximum != roundedMaxY) onMaximumChange(roundedMaxY)
        }

        return ScrollableBarGraphMetrics(
            gridHeight = gridHeight,
            gridWidth = gridWidth,
            rectList = rectList,
            monthList = monthList
        )
    }

    /**
     * Drawing Grid lines behind the graph on x and y axis
     */
    internal fun drawGrid(textMeasurer: TextMeasurer) {
        scope.run {
            drawSelector()

            drawLine(
                start = Offset(0f, 0f),
                end = Offset(metrics.gridWidth, 0f),
                color = gridColor,
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), -xOffset.toFloat())
            )

            drawLine(
                start = Offset(0f + xOffset, metrics.gridHeight),
                end = Offset(xItemSpacing * data.size + xOffset, metrics.gridHeight),
                color = gridColor,
                strokeWidth = 1.dp.toPx(),
            )

            for (i in 0..data.size) {
                val x = xItemSpacing * i + xOffset
                val yStart = metrics.gridHeight + if (i == 0 || i == data.size) 12 else 6
                val yEnd = metrics.gridHeight - if (i == 0 || i == data.size) 12 else 6
                drawLine(
                    start = Offset(x, yStart),
                    end = Offset(x, yEnd),
                    color = gridColor,
                    strokeWidth = 1.dp.toPx(),
                )
            }

            drawTextLabelsOverXAndYAxis(textMeasurer)

            //Drawing text labels over the y- axis
            val dataSize = DataSize(maximum).toStringParts(metric = metric)
            val maxLabelPaint = textPaint().apply {
                color = gridColor.toArgb()
                textAlign = Paint.Align.LEFT
            }
            drawContext.canvas.nativeCanvas.drawText(
                dataSize.first + " " + dataSize.third,
                metrics.gridWidth + 4.sp.toPx(),
                0f + 4.sp.toPx(),
                maxLabelPaint
            )
        }
    }

    private fun DrawScope.drawTextLabelsOverXAndYAxis(textMeasurer: TextMeasurer) {
        val monthPadding = 4.dp.toPx()
        val dayLabelPaint = textPaint()
        for (i in visibleIndices) {
            val label = data[i].label ?: continue
            val xBottomLabel = xItemSpacing * (i + 0.5f)
            if (data[i].highlight) {
                drawRoundRect(
                    color = onBackgroundColor,
                    topLeft = Offset(
                        xItemSpacing * i + xOffset,
                        size.height - 12.sp.toPx()
                    ),
                    size = Size(xItemSpacing, 16.sp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
            }
            dayLabelPaint.color = (if (data[i].highlight) backgroundColor else gridColor).toArgb()
            dayLabelPaint.isUnderlineText = isDayLabelUnderlined(i)
            drawContext.canvas.nativeCanvas.drawText(
                label,
                xBottomLabel + xOffset,
                size.height,
                dayLabelPaint
            )
        }

        var lastVisibility = 1
        var lastOffset: Float = Float.MAX_VALUE
        for (i in metrics.monthList.size-1 downTo 0) {
            val month = metrics.monthList[i]
            val monthEndIndex = if (i == metrics.monthList.lastIndex) data.size else metrics.monthList[i + 1].startIndex
            val result = textMeasurer.measure(
                if (selectionMode == Timespan.Month &&
                    selectedIndex in month.startIndex until monthEndIndex
                ) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(month.name) }
                    }
                } else {
                    AnnotatedString(month.name)
                }
            )
            val yOffset = (-result.size.height).toFloat() + 8.dp.toPx()

            val snap = lastVisibility != -1 && month.visible == -1
            var labelX = if (snap && lastOffset != 0f) 0f else month.xOffset

            val diffVsLast = labelX + result.size.width.toFloat() - lastOffset + 16.dp.toPx()
            if (diffVsLast >= 0) labelX -= diffVsLast

            lastVisibility = month.visible
            lastOffset = labelX - 6 * monthPadding

            drawLine(
                start = Offset(labelX - monthPadding, 0f),
                end = Offset(labelX + monthPadding + result.size.width, 0f),
                color = backgroundColor,
                alpha = 1f,
                strokeWidth = 1.5.dp.toPx(),
            )

            val overlapRatio = -(labelX - metrics.gridWidth) / result.size.width
            val textOffset = Offset(labelX, yOffset)
            if (overlapRatio in 0f..1f) {
                val textBrush = Brush.horizontalGradient(
                    0f to gridColor, overlapRatio - 0.1f to gridColor, overlapRatio to backgroundColor,
                    startX = 0f,
                    endX = result.size.width.toFloat(),
                )
                drawText(result, textBrush, textOffset)
            }
            else {
                val textColor = if (overlapRatio > 1f) gridColor else backgroundColor
                drawText(result, textColor, textOffset)
            }
        }
    }

    internal fun drawBars(cornerRadius: CornerRadius) {
        scope.run {
            val path1 = Path()
            val path2 = Path()
            metrics.rectList.forEach { doubleBar ->
                if (doubleBar.ratio != 0f) {
                    path1.apply {
                        addRoundRect(
                            RoundRect(
                                rect = doubleBar.rect.copy(
                                    top = doubleBar.rect.bottom - doubleBar.rect.height * doubleBar.ratio + padding,
                                ),
                                cornerRadius = cornerRadius
                            )
                        )
                    }
                }
                if (doubleBar.ratio != 1f) {
                    path2.apply {
                        addRoundRect(
                            RoundRect(
                                rect = doubleBar.rect.copy(
                                    bottom = doubleBar.rect.bottom - doubleBar.rect.height * doubleBar.ratio - padding
                                ),
                                cornerRadius = cornerRadius
                            )
                        )
                    }
                }
            }
            drawPath(
                path = path1,
                color = primaryColor
            )
            drawPath(
                path = path2,
                color = secondaryColor
            )
        }
    }

    private fun DrawScope.drawSelector() {
        translate(selectorOffset + xItemSpacing / 2, size.height + 16.dp.toPx()) {
            rotate(-90f, Offset.Zero) {
                drawPath(path = selectorPath, brush = selectorBrush)
            }
        }
    }
}
