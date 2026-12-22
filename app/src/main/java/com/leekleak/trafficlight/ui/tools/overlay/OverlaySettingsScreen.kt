package com.leekleak.trafficlight.ui.tools.overlay

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.SettingsCategoryColumn
import com.leekleak.core.ui.components.TypeSelector
import com.leekleak.core.ui.components.preference.Preference
import com.leekleak.core.ui.components.preference.SwitchPreference
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.trafficlight.services.overlay.OverlayFrame
import com.leekleak.trafficlight.services.overlay.SpeedGraphOverlay

private const val PREVIEW_SPEED = 3_900_000L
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
                        OverlayType.Graph -> SpeedGraphOverlay(speed = PREVIEW_SPEED, history = PreviewHistory)
                    }
                }
            }
            Preference(
                title = stringResource(R.string.reset_position),
                icon = R.drawable.reset_wrench,
                onClick = resetOverlayPosition,
            )
        }
    }
}

@Composable
private fun OverlayType.label(): String = stringResource(
    when (this) {
        OverlayType.Graph -> R.string.graph
    }
)
