package com.leekleak.core.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

val BOTTOM_NAVBAR_PADDING = FloatingToolbarDefaults.ContainerSize + FloatingToolbarDefaults.ScreenOffset - 8.dp

val SIDE_NAVBAR_WIDTH = 96.dp
val SIDE_NAVBAR_PADDING = SIDE_NAVBAR_WIDTH + 16.dp

val LocalNavigationBarPadding = compositionLocalOf { PaddingValues(bottom = BOTTOM_NAVBAR_PADDING) }

@Composable
fun useNavigationRail(): Boolean {
    val info = currentWindowAdaptiveInfo()
    return !info.windowPosture.isTabletop &&
        info.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) &&
        info.windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
}

@Composable
fun useTwoPaneLayout(): Boolean = currentWindowAdaptiveInfo().windowSizeClass
    .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
