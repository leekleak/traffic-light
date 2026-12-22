package com.leekleak.trafficlight.ui.tools.overlay

import android.app.Activity
import androidx.appstate.transform.transform
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.model.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

const val DEFAULT_OVERLAY_SPACING = 16

data class OverlayUiState(
    val overlay: Boolean = false,
    val overlayPermission: Boolean = false,
    val overlayType: OverlayType = OverlayType.Graph,
    val portraitOnly: Boolean = false,
    val spacing: Int = DEFAULT_OVERLAY_SPACING,
    val slim: Boolean = false,
)

enum class OverlayType {
    Graph,
    Split,
}

class OverlayScreenVM(
    private val appPreferenceRepo: AppPreferenceRepo,
    private val permissionManager: PermissionManager,
) : ViewModel() {
    private val expectingPermission = MutableStateFlow(false)

    val uiState: State<OverlayUiState> = transform(
        initialValue = OverlayUiState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val overlay by appPreferenceRepo.overlay.collectAsState(false)
        val overlayType by appPreferenceRepo.overlayType.collectAsState(OverlayType.Graph)
        val portraitOnly by appPreferenceRepo.overlayPortraitOnly.collectAsState(false)
        val spacing by appPreferenceRepo.overlaySpacing.collectAsState(DEFAULT_OVERLAY_SPACING)
        val slim by appPreferenceRepo.overlaySlim.collectAsState(false)
        val overlayPermission by permissionManager.overlayPermission.collectAsState()

        OverlayUiState(
            overlay = overlay,
            overlayPermission = overlayPermission,
            overlayType = overlayType,
            portraitOnly = portraitOnly,
            spacing = spacing,
            slim = slim,
        )
    }

    fun setOverlay(enabled: Boolean, activity: Activity?) {
        if (enabled && !permissionManager.overlayPermission.value) {
            expectingPermission.value = true
            permissionManager.askOverlayPermission(activity)
        } else {
            expectingPermission.value = false
            viewModelScope.launch { appPreferenceRepo.setOverlay(enabled) }
        }
    }

    fun setOverlayType(value: OverlayType) {
        viewModelScope.launch { appPreferenceRepo.setOverlayType(value) }
    }

    fun setPortraitOnly(value: Boolean) {
        viewModelScope.launch { appPreferenceRepo.setOverlayPortraitOnly(value) }
    }

    fun setSpacing(value: Int) {
        viewModelScope.launch { appPreferenceRepo.setOverlaySpacing(value) }
    }

    fun setSlim(value: Boolean) {
        viewModelScope.launch { appPreferenceRepo.setOverlaySlim(value) }
    }

    fun resetOverlayPosition() {
        viewModelScope.launch { appPreferenceRepo.resetOverlayPosition() }
    }

    fun onOverlayPermissionChanged(granted: Boolean) {
        if (!granted) {
            expectingPermission.value = false
            return
        }
        if (expectingPermission.value) {
            expectingPermission.value = false
            viewModelScope.launch { appPreferenceRepo.setOverlay(true) }
        }
    }
}
