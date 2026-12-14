package com.leekleak.trafficlight.ui.tools.notification

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.leekleak.core.R

enum class NotificationAccent {
    Default,
    Primary,
    Secondary,
    Tertiary
}

@Composable
internal fun NotificationAccent.label(): String = stringResource(
    when (this) {
        NotificationAccent.Primary -> R.string.primary
        NotificationAccent.Secondary -> R.string.secondary
        NotificationAccent.Tertiary -> R.string.tertiary
        NotificationAccent.Default -> R.string.default_accent
    }
)

@Composable
internal fun NotificationAccent.color(): Color = when (this) {
    NotificationAccent.Primary -> MaterialTheme.colorScheme.primaryContainer
    NotificationAccent.Secondary -> MaterialTheme.colorScheme.secondaryContainer
    NotificationAccent.Tertiary -> MaterialTheme.colorScheme.tertiaryContainer
    NotificationAccent.Default -> MaterialTheme.colorScheme.surfaceContainerHigh
}

@Composable
internal fun NotificationAccent.onColor(): Color = when (this) {
    NotificationAccent.Primary -> MaterialTheme.colorScheme.onPrimaryContainer
    NotificationAccent.Secondary -> MaterialTheme.colorScheme.onSecondaryContainer
    NotificationAccent.Tertiary -> MaterialTheme.colorScheme.onTertiaryContainer
    NotificationAccent.Default -> MaterialTheme.colorScheme.onSurface
}