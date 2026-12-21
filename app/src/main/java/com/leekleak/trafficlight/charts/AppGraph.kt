package com.leekleak.trafficlight.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.components.SlideAnimatedVisibility
import com.leekleak.core.ui.theme.AppTheme
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.formattedParts
import com.leekleak.core.util.toSp
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DayUsage
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.AppManager.Companion.removedApp
import com.leekleak.trafficlight.model.AppManager.Companion.tetheringApp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds

private val BarHeight = 40.dp
private val BarSpacing = 8.dp
private val TextPadding = 6.dp
private const val MaxApps = 3
private const val LegendTaps = 5
private const val TiltDegrees = 15f

private class FallingIconState {
    private var remaining = LegendTaps
    private var busy = false
    val rotation = Animatable(0f)
    val fall = Animatable(0f)
    val alpha = Animatable(1f)

    suspend fun tap(haptic: HapticFeedback) = coroutineScope {
        if (busy || remaining <= 0) return@coroutineScope
        remaining -= 1
        haptic.performHapticFeedback(
            if (remaining == 0) HapticFeedbackType.LongPress
            else HapticFeedbackType.Confirm
        )
        rotation.animateTo(
            targetValue =
                when (rotation.targetValue) {
                    TiltDegrees -> -TiltDegrees
                    else -> TiltDegrees
                },
            animationSpec = tween(150)
        )
        if (remaining > 0) return@coroutineScope

        busy = true
        launch { fall.animateTo(1f, tween(250, easing = EaseIn)) }
        launch { alpha.animateTo(0f, tween(250, easing = EaseIn)) }
        delay(3000L.milliseconds)
        fall.snapTo(0f)
        rotation.snapTo(0f)
        alpha.animateTo(1f)
        remaining = LegendTaps
        busy = false
    }
}

@Composable
fun AppGraph(
    data: List<AppUsage>?,
    alternateColor: Boolean = false,
) {
    var showPlaceholder by remember { mutableStateOf(false) }
    LaunchedEffect(data.isNullOrEmpty()) {
        if (data.isNullOrEmpty()) {
            delay(500.milliseconds)
            showPlaceholder = true
        } else {
            showPlaceholder = false
        }
    }
    if (data.isNullOrEmpty()) {
        val height = BarHeight * MaxApps + BarSpacing * (MaxApps - 1)
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(height)) {
            SlideAnimatedVisibility (
                modifier = Modifier.align(Alignment.Center),
                visible = showPlaceholder
            ) {
                Text(
                    text = stringResource(R.string.no_usage_detected),
                    textAlign = TextAlign.Center,
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        return
    }

    val maxUsage = max(data.first().usage.totalUsage, 1L).toFloat()
    val textMeasurer = rememberTextMeasurer()
    val baseTextStyle = LocalTextStyle.current
    val valueFontSize = 42.dp.toSp
    val unitFontSize = 36.dp.toSp
    val shape = MaterialTheme.shapes.medium
    val barColor = if (alternateColor) colorScheme.tertiary else colorScheme.primary
    val onBarColor = if (alternateColor) colorScheme.onTertiary else colorScheme.onPrimary
    val onBackgroundColor = colorScheme.onBackground
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val graphHeight = BarHeight * data.size + BarSpacing * (data.size - 1)
    val fallDistancePx = with(LocalDensity.current) { (graphHeight + BarHeight).toPx() }
    val iconStates = remember(data) {
        data.associate { it.app.uid to FallingIconState() }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(BarSpacing)
    ) {
        data.forEachIndexed { index, usage ->
            val totalUsage = usage.usage.totalUsage
            val textParts = DataSize(totalUsage).formattedParts()
            val font = remember(index) { googleSans(weight = 600f - 100f * index, width = 60f, roundness = 40f) }
            val annotatedString = remember(textParts, font, valueFontSize, unitFontSize) {
                buildAnnotatedString {
                    withStyle(style = SpanStyle(fontFamily = font, fontSize = valueFontSize)) {
                        append(textParts.first + textParts.second)
                    }
                    withStyle(style = SpanStyle(fontFamily = font, fontSize = unitFontSize)) {
                        append(textParts.third)
                    }
                }
            }
            val state = iconStates.getValue(usage.app.uid)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .pointerInput(state) {
                            detectTapGestures {
                                scope.launch { state.tap(haptic) }
                            }
                        }
                        .graphicsLayer {
                            rotationZ = state.rotation.value
                            translationY = state.fall.value * fallDistancePx
                            alpha = state.alpha.value
                        }
                ) {
                    usage.app.GetIcon(Modifier.fillMaxSize())
                }
                Spacer(
                    Modifier
                        .weight(1f)
                        .height(BarHeight)
                        .drawWithCache {
                            val textLayout = textMeasurer.measure(
                                text = annotatedString,
                                style = baseTextStyle.merge(fontFamily = font),
                                softWrap = false,
                            )
                            val barWidth = size.width * (totalUsage / maxUsage)
                            val barOutline = shape.createOutline(Size(barWidth, size.height), layoutDirection, this)
                            val padding = TextPadding.toPx()
                            val labelInsideBar = textLayout.size.width <= barWidth - 8.dp.toPx()
                            val textTop = (size.height + 2.dp.toPx() - textLayout.size.height) / 2f
                            val textTopLeft = Offset(
                                if (labelInsideBar) padding else barWidth + BarSpacing.toPx() + padding,
                                textTop,
                            )
                            val textColor = if (labelInsideBar) onBarColor else onBackgroundColor

                            onDrawBehind {
                                drawOutline(barOutline, barColor)
                                drawText(textLayout, textColor, textTopLeft)
                            }
                        }
                )
            }
        }
    }
}

private fun sampleAppUsage(): List<AppUsage> = listOf(
    AppUsage(tetheringApp, DayUsage(usage1 = 1_800_000_000L, usage2 = 320_000_000L)),
    AppUsage(removedApp, DayUsage(usage1 = 240_000_000L, usage2 = 90_000_000L)),
    AppUsage(otherUsersApp, DayUsage(usage1 = 96_000_000L, usage2 = 12_000_000L)),
)

@PreviewLightDark
@Composable
private fun AppGraphPreview() {
    AppTheme {
        Column(Modifier.background(colorScheme.background)) {
            AppGraph(data = sampleAppUsage())
        }
    }
}
