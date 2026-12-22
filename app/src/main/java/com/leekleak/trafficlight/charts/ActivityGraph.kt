package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.core.util.DataSize
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.ceil

data class ActivityDay(
    val date: LocalDate,
    val usage: Long = 0L,
    val nominalDailyBudget: Long = 0L,
)

private data class MonthGroup(
    val startIndex: Int,
    val dayCount: Int,
    val monthOffset: Int,
    val leading: Int,
    val monthEnd: Int,
    val columns: Int,
    val label: String,
)

private val CellSize = 28.dp
private val InnerPadding = 8.dp
private val MarkerThickness = 2.dp
private const val DotScale = 0.9f
private const val UnselectedCornerScale = 0.12f
private const val EmptyBrightness = 0f
private const val BudgetBrightness = 0.8f
private const val PlaceholderDays = 90

private fun placeholderDays(): List<ActivityDay> {
    val today = LocalDate.now()
    return List(PlaceholderDays) { index ->
        ActivityDay(date = today.minusDays(PlaceholderDays - 1L - index))
    }
}

@Composable
fun ActivityGraph(
    data: List<ActivityDay>?,
    periodStart: LocalDate?,
    selectedDate: LocalDate?,
    onSelectDate: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val days = data ?: remember { placeholderDays() }
    if (days.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val errorColor = MaterialTheme.colorScheme.error
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    val calloutColor = MaterialTheme.colorScheme.surfaceContainer

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val calloutValueStyle = MaterialTheme.typography.titleMedium.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
    )

    val scrollState = rememberScrollState()
    val weekFields = remember { WeekFields.of(Locale.getDefault()) }
    val firstDayOfWeek = weekFields.firstDayOfWeek

    val monthGroups = remember(days, firstDayOfWeek) {
        val groups = mutableListOf<MonthGroup>()
        var index = 0
        while (index < days.size) {
            val first = days[index].date
            var end = index + 1
            while (end < days.size &&
                days[end].date.year == first.year &&
                days[end].date.monthValue == first.monthValue
            ) end++
            val dayCount = end - index
            val monthOffset = (first.withDayOfMonth(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
            val monthEnd = monthOffset + first.lengthOfMonth()
            groups += MonthGroup(
                startIndex = index,
                dayCount = dayCount,
                monthOffset = monthOffset,
                leading = monthOffset + first.dayOfMonth - 1,
                monthEnd = monthEnd,
                columns = ceil(monthEnd / 7.0).toInt(),
                label = first.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            )
            index = end
        }
        groups
    }
    val totalColumns = remember(monthGroups) { monthGroups.sumOf { it.columns } }
    val labelLayouts = remember(monthGroups, textMeasurer, labelStyle) {
        monthGroups.map { textMeasurer.measure(it.label, labelStyle) }
    }
    val shapeAnimations = remember(days.size) {
        List(days.size) { Animatable(0f) }
    }

    val metric = LocalSizeMetric.current
    val selectedDay = days.firstOrNull { it.date == selectedDate }
    val calloutTitleLayout = selectedDate?.let { date ->
        remember(date, labelStyle) {
            textMeasurer.measure(
                date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                labelStyle,
            )
        }
    }
    val calloutValueLayout = selectedDay?.let { day ->
        remember(day.usage, metric, calloutValueStyle) {
            textMeasurer.measure(DataSize(day.usage).toString(metric = metric), calloutValueStyle)
        }
    }
    val calloutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val shapeSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val calloutAlpha = remember { Animatable(0f) }
    LaunchedEffect(selectedDate) {
        if (selectedDate != null) calloutAlpha.animateTo(1f, calloutSpec)
    }

    LaunchedEffect(selectedDate, shapeAnimations) {
        shapeAnimations.forEachIndexed { index, animation ->
            val target = if (days.getOrNull(index)?.date == selectedDate) 1f else 0f
            launch { animation.animateTo(target, shapeSpec) }
        }
    }

    LaunchedEffect(days) {
        if (scrollState.maxValue > 0) scrollState.scrollTo(scrollState.maxValue)
    }

    val layoutDirection = LocalLayoutDirection.current
    val startPadding = contentPadding.calculateStartPadding(layoutDirection)

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
        Canvas(
            modifier = Modifier
                .pointerInput(data, selectedDate, monthGroups, contentPadding) {
                    if (data == null) return@pointerInput
                    detectTapGestures { offset ->
                        val cell = CellSize.toPx()
                        val inner = InnerPadding.toPx()
                        var x = offset.x + scrollState.value - startPadding.toPx() - inner - cell
                        val row = ((offset.y - inner) / cell).toInt()
                        if (row !in 0..6) return@detectTapGestures

                        for (group in monthGroups) {
                            if (x < 0f) return@detectTapGestures
                            val span = group.columns * cell
                            if (x < span) {
                                val col = (x / cell).toInt()
                                val index = group.startIndex + col * 7 + row - group.leading
                                if (index < group.startIndex || index >= group.startIndex + group.dayCount) {
                                    return@detectTapGestures
                                }
                                val day = days[index]
                                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onSelectDate(day.date.takeIf { it != selectedDate })
                                return@detectTapGestures
                            }
                            x -= span + cell
                        }
                    }
                }
                .horizontalScroll(scrollState)
                .padding(contentPadding)
                .width(CellSize * (totalColumns + monthGroups.size) + InnerPadding * 2)
                .height(CellSize * 7 + InnerPadding * 2)
                .padding(InnerPadding)
        ) {
            val cell = CellSize.toPx()
            val dot = cell * DotScale
            val inset = (cell - dot) / 2
            val marker = MarkerThickness.toPx()
            val minCorner = dot * UnselectedCornerScale

            val placeholderDot = dot * 0.4f
            val placeholderColor = primaryColor.copy(alpha = 0.22f)

            val groupXs = FloatArray(monthGroups.size)
            var acc = cell
            monthGroups.forEachIndexed { groupIndex, group ->
                groupXs[groupIndex] = acc
                acc += group.columns * cell + cell
            }

            monthGroups.forEachIndexed { groupIndex, group ->
                val groupX = groupXs[groupIndex]

                val dividerX = groupX - cell / 2f
                drawLine(
                    color = dividerColor,
                    start = Offset(dividerX, 0f),
                    end = Offset(dividerX, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                val label = labelLayouts[groupIndex]
                rotate(90f, pivot = Offset(dividerX, size.height / 2f)) {
                    val pad = 8.dp.toPx()
                    val backgroundWidth = label.size.width + pad * 2 // Note that this is the height due to 90 deg rotation
                    drawRoundRect(
                        color = surfaceColor,
                        topLeft = Offset(dividerX - backgroundWidth / 2f, size.height / 2f - label.size.height / 2f),
                        size = Size(backgroundWidth, label.size.height.toFloat()),
                    )
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(dividerX - label.size.width / 2f, size.height / 2f - label.size.height / 2f)
                    )
                }

                for (position in group.monthOffset until group.monthEnd) {
                    if (position - group.leading in 0 until group.dayCount) continue
                    val col = position / 7
                    val row = position % 7
                    drawCircle(
                        color = placeholderColor,
                        radius = placeholderDot / 2,
                        center = Offset(groupX + col * cell + cell / 2, row * cell + cell / 2)
                    )
                }

                for (dayIndex in 0 until group.dayCount) {
                    val index = group.startIndex + dayIndex
                    val day = days[index]
                    val position = group.leading + dayIndex
                    val col = position / 7
                    val row = position % 7
                    val left = groupX + col * cell + inset
                    val top = row * cell + inset

                    val ratio = if (day.nominalDailyBudget > 0L) {
                        (day.usage.toFloat() / day.nominalDailyBudget.toFloat()).coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    val brightness = when {
                        ratio <= 0f -> EmptyBrightness
                        ratio >= 1f -> 1f
                        else -> 0.15f + ratio * (BudgetBrightness - 0.15f)
                    }
                    val dotColor = lerp(baseColor, primaryColor, brightness)

                    val shapeProgress = shapeAnimations.getOrNull(index)?.value ?: 0f
                    val corner = minCorner + (dot / 2 - minCorner) * shapeProgress

                    drawRoundRect(
                        color = dotColor,
                        topLeft = Offset(left, top),
                        size = Size(dot, dot),
                        cornerRadius = CornerRadius(corner, corner)
                    )

                    if (shapeProgress > 0f) {
                        drawCircle(
                            color = surfaceColor,
                            radius = placeholderDot / 2 * shapeProgress,
                            center = Offset(left + dot / 2, top + dot / 2)
                        )
                    }
                }
            }

            val markerIndex = periodStart?.let { start ->
                days.indexOfFirst { it.date == start }
            } ?: -1
            if (markerIndex > 0) {
                val currentGroupIndex = monthGroups.indexOfFirst {
                    markerIndex >= it.startIndex && markerIndex < it.startIndex + it.dayCount
                }
                if (currentGroupIndex >= 0) {
                    val group = monthGroups[currentGroupIndex]
                    val local = markerIndex - group.startIndex + group.leading
                    val col = local / 7
                    val row = local % 7

                    val y = row * cell
                    drawRect(
                        color = errorColor,
                        topLeft = Offset(groupXs[currentGroupIndex] + col * cell, y - marker / 2),
                        size = Size(cell, marker)
                    )
                }
            }

            if (calloutTitleLayout != null && calloutValueLayout != null) {
                val selectedIndex = days.indexOfFirst { it.date == selectedDate }
                val selectedGroupIndex = monthGroups.indexOfFirst {
                    selectedIndex >= it.startIndex && selectedIndex < it.startIndex + it.dayCount
                }
                if (selectedIndex >= 0 && selectedGroupIndex >= 0) {
                    val group = monthGroups[selectedGroupIndex]
                    val local = selectedIndex - group.startIndex + group.leading
                    val col = local / 7
                    val row = local % 7
                    val cellCenterX = groupXs[selectedGroupIndex] + col * cell + cell / 2
                    val cellTop = row * cell

                    val hPad = 12.dp.toPx()
                    val vPad = 8.dp.toPx()
                    val lineGap = 2.dp.toPx()
                    val triHeight = 8.dp.toPx()
                    val triWidth = 12.dp.toPx()

                    val bubbleWidth = maxOf(calloutTitleLayout.size.width, calloutValueLayout.size.width) + hPad * 2
                    val bubbleHeight = calloutTitleLayout.size.height + calloutValueLayout.size.height + lineGap + vPad * 2
                    val bubbleLeft = (cellCenterX - bubbleWidth / 2)
                        .coerceIn(0f, (size.width - bubbleWidth).coerceAtLeast(0f))

                    val above = row >= 3
                    val tipY = if (above) cellTop else cellTop + cell
                    val bubbleTop = if (above) tipY - triHeight - bubbleHeight else tipY + triHeight
                    val bubbleEdgeY = if (above) bubbleTop + bubbleHeight - 1 else bubbleTop + 1

                    val alpha = calloutAlpha.value
                    val pointer = Path().apply {
                        moveTo(cellCenterX - triWidth / 2, bubbleEdgeY)
                        lineTo(cellCenterX + triWidth / 2, bubbleEdgeY)
                        lineTo(cellCenterX, tipY)
                        close()
                    }
                    drawPath(path = pointer, color = calloutColor, alpha = alpha)
                    drawRoundRect(
                        color = calloutColor,
                        topLeft = Offset(bubbleLeft, bubbleTop),
                        size = Size(bubbleWidth, bubbleHeight),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                        alpha = alpha,
                    )
                    drawText(
                        textLayoutResult = calloutTitleLayout,
                        topLeft = Offset(
                            bubbleLeft + (bubbleWidth - calloutTitleLayout.size.width) / 2,
                            bubbleTop + vPad,
                        ),
                        alpha = alpha,
                    )
                    drawText(
                        textLayoutResult = calloutValueLayout,
                        topLeft = Offset(
                            bubbleLeft + (bubbleWidth - calloutValueLayout.size.width) / 2,
                            bubbleTop + vPad + calloutTitleLayout.size.height + lineGap,
                        ),
                        alpha = alpha,
                    )
                }
            }
        }
    }
}
