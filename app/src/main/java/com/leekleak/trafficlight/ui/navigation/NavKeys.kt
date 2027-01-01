package com.leekleak.trafficlight.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.leekleak.trafficlight.database.DataPlan
import kotlinx.serialization.Serializable

/**
 * Main screens
 */

@Serializable
data object OverviewKey : NavKey

@Serializable
data class DataPlansKey(
    val selectedPlanHash: String? = null,
    // The widget list, which handles plans and their selection is unrelated to this key, so a tiny
    // timestamp helps double check if the current state is the one we want.
    val openedAt: Long = 0,
) : NavKey

@Serializable
data object HistoryKey : NavKey

@Serializable
data object DataUsageKey : NavKey

@Serializable
data object ToolsKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object UsagePermissionRequestKey : NavKey

val mainScreens = listOf(OverviewKey, DataPlansKey(), HistoryKey, DataUsageKey, ToolsKey)

@Serializable
data object IperfScreenKey : NavKey

@Serializable
data class PlanConfigKey(val dataPlan: DataPlan) : NavKey

@Serializable
data object NotificationSettingsKey : NavKey
@Serializable
data object NotificationAdvancedSettingsKey : NavKey
@Serializable
data object OverlaySettingsKey : NavKey
@Serializable
data object LibraryLicenseScreen : NavKey