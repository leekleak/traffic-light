package com.leekleak.trafficlight.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.leekleak.core.R
import com.leekleak.trafficlight.MainActivity
import com.leekleak.trafficlight.ui.navigation.planIntent
import com.leekleak.trafficlight.ui.theme.backgrounds

class Widget: GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Exact

    override val previewSizeMode = SizeMode.Responsive(
        setOf(
            DpSize(250.dp, 200.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                WidgetContent(currentState())
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            GlanceTheme {
                Preview()
            }
        }
    }

    @Composable
    private fun WidgetContent(state: Preferences) {
        val usageString = state[LAST_USAGE]
        if (usageString == null) {
            MissingPlanWidgetContent()
            return
        }

        val unitString = state[LAST_UNIT] ?: ""
        BoxBackground(
            planHash = state[SUBSCRIBER_ID_HASH],
            uiBackground = state[BACKGROUND] ?: 0,
            simNumber = state[SIM_NUMBER] ?: 0,
            carrierName = state[CARRIER_NAME] ?: "",
        ) {
            if (state[LAST_CONFIGURED] == true) {
                ConfiguredWidgetContent(
                    usageString = usageString,
                    quotaString = state[LAST_MAX] ?: "",
                    unitString = unitString,
                    progress = state[LAST_PROGRESS],
                    resetString = state[LAST_RESET] ?: "",
                )
            } else {
                UnconfiguredWidgetContent(
                    usageString = usageString,
                    unitString = unitString,
                )
            }
        }
    }

    @OptIn(ExperimentalGlancePreviewApi::class)
    @Composable
    @Preview(widthDp = 400, heightDp = 200)
    private fun Preview() {
        BoxBackground(
            planHash = null,
            uiBackground = 2,
            simNumber = 1,
            carrierName = "AT&T"
        ) {
            ConfiguredWidgetContent(
                usageString = "8.5",
                quotaString = "20",
                unitString = "GB",
                progress = 8.5f / 20f,
                resetString = "Resets in 8 days",
            )
        }
    }

    @Composable
    private fun ConfiguredWidgetContent(
        usageString: String,
        quotaString: String,
        unitString: String,
        progress: Float?,
        resetString: String,
    ) {
        val size = LocalSize.current
        val usageFontSize = (size.width.value / 4).coerceIn(32f, 72f).sp
        val unitFontSize = (usageFontSize.value * 0.56).sp

        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = GlanceModifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = usageString,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = usageFontSize,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = "${if (progress != null) "/$quotaString" else "" }$unitString",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = unitFontSize,
                    ),
                    maxLines = 1,
                )
            }
        }
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp),
                text = resetString,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                ),
            )
            if (progress != null) {
                LinearProgressIndicator(
                    modifier = GlanceModifier
                        .height(4.dp)
                        .fillMaxWidth(),
                    color = GlanceTheme.colors.primary,
                    backgroundColor = GlanceTheme.colors.primaryContainer,
                    progress = progress,
                )
            }
        }
    }

    @Composable
    private fun UnconfiguredWidgetContent(usageString: String, unitString: String) {
        val size = LocalSize.current
        val usageFontSize = (size.width.value / 4).coerceIn(32f, 72f).sp
        val unitFontSize = (usageFontSize.value * 0.56).sp

        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = GlanceModifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = usageString,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = usageFontSize,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = unitString,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = unitFontSize,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text = LocalContext.current.getString(R.string.this_month),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 18.sp,
                ),
            )
        }
    }

    @Composable
    private fun MissingPlanWidgetContent() {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(24.dp)
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = LocalContext.current.getString(R.string.data_plan_unavailable),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }

    @Composable
    private fun BoxBackground(
        planHash: String?,
        uiBackground: Int,
        simNumber: Int,
        carrierName: String,
        content: @Composable (() -> Unit)
    ) {
        val cornerRadius = 24.dp
        val openAction = planHash?.let { actionStartActivity(planIntent(LocalContext.current, it)) }
            ?: actionStartActivity<MainActivity>()
        Box(
            modifier = GlanceModifier
                .background(GlanceTheme.colors.primary)
                .padding(2.dp)
                .cornerRadius(cornerRadius)
                .clickable(openAction),
        ) {
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.surface)
                    .cornerRadius(cornerRadius)
            ) {
                backgrounds.getOrNull(uiBackground)?.let { background ->
                    Image(
                        modifier = GlanceModifier.fillMaxSize(),
                        provider = ImageProvider(background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primaryContainer)
                    )
                }
                Row(GlanceModifier.padding(12.dp).fillMaxWidth()) {
                    SimIcon(simNumber)
                    Text(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        text = carrierName,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            textAlign = TextAlign.End
                        ),
                        maxLines = 1,
                    )
                }
                content()
            }
        }
    }

    @Composable
    private fun SimIcon(number: Int) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                provider = ImageProvider(R.drawable.sim_card),
                contentDescription = null,
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface)
            )
            Text(
                modifier = GlanceModifier.padding(top = 2.dp, start = 0.5.dp),
                text = number.toString(),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                ),
            )
        }
    }
    companion object {
        val SUBSCRIBER_ID_HASH = stringPreferencesKey("sub_id")
        val CARRIER_NAME = stringPreferencesKey("carrier")
        val SIM_NUMBER = intPreferencesKey("sim_number")
        val LAST_USAGE = stringPreferencesKey("last_usage")
        val LAST_MAX = stringPreferencesKey("last_max")
        val LAST_UNIT = stringPreferencesKey("last_unit")
        val LAST_RESET = stringPreferencesKey("last_reset")
        val LAST_CONFIGURED = booleanPreferencesKey("last_configured")
        val BACKGROUND = intPreferencesKey("ui_background")
        val LAST_PROGRESS = floatPreferencesKey("last_progress")
    }
}