package com.leekleak.trafficlight.ui.tools.overlay

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.SettingsCategoryColumn
import com.leekleak.core.ui.components.TypeSelector
import com.leekleak.core.ui.components.preference.Preference
import com.leekleak.core.ui.components.preference.SliderPreference
import com.leekleak.core.ui.components.preference.SwitchPreference
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.trafficlight.services.overlay.OverlayFrame
import com.leekleak.trafficlight.services.overlay.SpeedGraphOverlay
import com.leekleak.trafficlight.services.overlay.SplitOverlay

private const val PREVIEW_SPEED = 3_900_000L
private const val PREVIEW_UP_SPEED = 420_000L
private val SpacingValues = (0L..96L step 8).map { it to "$it dp" }
private val PreviewHistory = listOf(
    0.8f, 1.1f, 0.9f, 1.6f, 2.4f, 2.1f, 1.5f, 1.2f, 1.9f, 3.0f,
    3.6f, 3.2f, 2.5f, 2.2f, 2.8f, 4.1f, 4.6f, 4.3f, 3.7f, 3.9f,
)

@Composable
fun OverlayScreen(
    navigator: Navigator,
    uiState: OverlayUiState,
    setOverlay: (Boolean, Activity?) -> Unit,
    setOverlayType: (OverlayType) -> Unit,
    setGraphSize: (GraphOverlaySize) -> Unit,
    setPortraitOnly: (Boolean) -> Unit,
    setSpacing: (Int) -> Unit,
    setSlim: (Boolean) -> Unit,
    resetOverlayPosition: () -> Unit,
    onOverlayPermissionChanged: (Boolean) -> Unit,
) {
    val activity = LocalActivity.current
    val overlayEnabled = uiState.overlay && uiState.overlayPermission

    LaunchedEffect(uiState.overlayPermission) {
        onOverlayPermissionChanged(uiState.overlayPermission)
    }

    HazeScaffold(
        title = stringResource(R.string.overlay),
        backAction = BackAction.Normal(navigator),
    ) {
        SettingsCategoryColumn {
            SwitchPreference(
                title = stringResource(R.string.overlay),
                icon = R.drawable.picture_in_picture,
                value = overlayEnabled,
                onValueChanged = { enabled -> setOverlay(enabled, activity) },
            )
            TypeSelector(
                types = OverlayType.entries,
                selected = uiState.overlayType,
                onSelect = setOverlayType,
                label = { it.label() },
                enabled = overlayEnabled,
            ) { type ->
                OverlayFrame {
                    when (type) {
                        OverlayType.Graph -> SpeedGraphOverlay(
                            speed = PREVIEW_SPEED,
                            history = PreviewHistory,
                            size = uiState.graphSize,
                        )
                        OverlayType.Split -> SplitOverlay(
                            up = PREVIEW_UP_SPEED,
                            down = PREVIEW_SPEED,
                            spacing = uiState.spacing.dp,
                            slim = uiState.slim,
                        )
                    }
                }
            }
        }
        CategoryTitleSmallText(stringResource(R.string.appearance))
        AnimatedContent(uiState.overlayType) { type ->
            when (type) {
                OverlayType.Graph -> SettingsCategoryColumn {
                    SliderPreference(
                        modifierLabelText = Modifier.widthIn(min = 88.dp),
                        title = stringResource(R.string.overlay_size),
                        icon = R.drawable.pan_zoom,
                        value = uiState.graphSize.ordinal.toLong(),
                        values = GraphOverlaySize.entries.map { it.ordinal.toLong() to it.label() },
                        enabled = overlayEnabled,
                        onValueChanged = { setGraphSize(GraphOverlaySize.entries[it.toInt()]) },
                    )
                }
                OverlayType.Split -> SettingsCategoryColumn {
                    SwitchPreference(
                        title = stringResource(R.string.overlay_portrait_only),
                        icon = R.drawable.mobile,
                        value = uiState.portraitOnly,
                        enabled = overlayEnabled,
                        onValueChanged = setPortraitOnly,
                    )
                    SwitchPreference(
                        title = stringResource(R.string.overlay_slim_mode),
                        summary = stringResource(R.string.overlay_slim_mode_description),
                        icon = R.drawable.horizontal_align_center,
                        value = uiState.slim,
                        enabled = overlayEnabled,
                        onValueChanged = setSlim,
                    )
                    SliderPreference(
                        modifierLabelText = Modifier.widthIn(min = 64.dp),
                        title = stringResource(R.string.overlay_spacing),
                        icon = R.drawable.format_letter_spacing,
                        value = uiState.spacing.toLong(),
                        values = SpacingValues,
                        enabled = overlayEnabled,
                        onValueChanged = { setSpacing(it.toInt()) },
                    )
                }
            }
        }
        CategoryTitleSmallText(stringResource(R.string.other))
        SettingsCategoryColumn {
            Preference(
                title = stringResource(R.string.reset_position),
                icon = R.drawable.reset_wrench,
                enabled = overlayEnabled,
                onClick = resetOverlayPosition,
            )
        }
    }
}

@Composable
private fun OverlayType.label(): String = stringResource(
    when (this) {
        OverlayType.Graph -> R.string.graph
        OverlayType.Split -> R.string.notification_type_split
    }
)

@Composable
private fun GraphOverlaySize.label(): String = stringResource(
    when (this) {
        GraphOverlaySize.Small -> R.string.overlay_size_small
        GraphOverlaySize.Medium -> R.string.overlay_size_medium
        GraphOverlaySize.Big -> R.string.overlay_size_big
    }
)
