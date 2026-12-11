package com.leekleak.trafficlight.ui.tools.notification

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.rememberNavBackStack
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.InfoCard
import com.leekleak.core.ui.components.LiveNotificationPreview
import com.leekleak.core.ui.components.NotificationWarningDialog
import com.leekleak.core.ui.components.ScreenPreview
import com.leekleak.core.ui.components.SeparateSpeedIconPreview
import com.leekleak.core.ui.components.SettingsCategoryColumn
import com.leekleak.core.ui.components.SlideAnimatedVisibility
import com.leekleak.core.ui.components.SpeedIconPreview
import com.leekleak.core.ui.components.gridItemShape
import com.leekleak.core.ui.components.preference.NavigatePreference
import com.leekleak.core.ui.components.preference.SwitchPreference
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.core.ui.theme.card
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.enabledAlpha
import com.leekleak.core.util.openLink
import com.leekleak.trafficlight.ui.navigation.NotificationAdvancedSettingsKey
import kotlinx.coroutines.launch

@Composable
fun NotificationScreen(
    navigator: Navigator,
    uiState: NotificationScreenUiState,
    setNotification: (Boolean) -> Unit,
    setNotificationType: (SpeedNotificationType) -> Unit,
    setSpeedBits: (Boolean) -> Unit,
    setNotificationAccent: (NotificationAccent) -> Unit,
) {
    HazeScaffold(
        title = stringResource(R.string.notification),
        backAction = BackAction.Normal(navigator),
        verticalArrangement = Arrangement.Top
    ) {
        val notificationsEnabled = uiState.notification && uiState.notificationPermission
        Column(
            modifier = Modifier.clip(MaterialTheme.shapes.large),
        ) {
            OnOffSetting(uiState, setNotification)
            Spacer(Modifier.height(4.dp))
            NotificationTypeSelector(
                selected = uiState.notificationType,
                onSelect = setNotificationType,
                enabled = notificationsEnabled,
            )
        }
        NotificationAppearanceSettings(
            uiState = uiState,
            setSpeedBits = setSpeedBits,
            setNotificationAccent = setNotificationAccent,
            enabled = notificationsEnabled,
        )
        CategoryTitleSmallText(stringResource(R.string.other))
        SettingsCategoryColumn {
            NavigatePreference(
                title = stringResource(R.string.advanced_settings),
                icon = R.drawable.settings,
                enabled = notificationsEnabled,
                onClick = { navigator.goTo(NotificationAdvancedSettingsKey) }
            )
        }
    }
}

@Composable
private fun OnOffSetting(
    uiState: NotificationScreenUiState,
    setNotification: (Boolean) -> Unit,
) {
    var showWarning by remember { mutableStateOf(false) }
    if (showWarning) {
        NotificationWarningDialog(onDismiss = { showWarning = false })
    }

    val notificationPermission = uiState.notificationPermission

    var expectingNotificationPermission by remember { mutableStateOf(false) }

    fun setNotificationsEnabled(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && uiState.activePlanNotificationsCount > 0) {
            showWarning = true
        }
        setNotification(enabled)
    }

    val notificationPermissionCallback =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) expectingNotificationPermission = false
        }

    LaunchedEffect(notificationPermission) {
        if (notificationPermission && expectingNotificationPermission) {
            expectingNotificationPermission = false
            setNotificationsEnabled(true)
        }
    }

    SwitchPreference(
        title = stringResource(R.string.notification),
        summary = stringResource(R.string.notification_description),
        iconContent = { SpeedIconPreview() },
        value = uiState.notification && notificationPermission,
        onValueChanged = { enabled ->
            if (enabled && !notificationPermission) {
                expectingNotificationPermission = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionCallback.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                }
            } else {
                expectingNotificationPermission = false
                setNotificationsEnabled(enabled)
            }
        },
    )
}

@Composable
private fun NotificationAppearanceSettings(
    uiState: NotificationScreenUiState,
    setSpeedBits: (Boolean) -> Unit,
    setNotificationAccent: (NotificationAccent) -> Unit,
    enabled: Boolean,
) {
    CategoryTitleSmallText(stringResource(R.string.appearance))

    SettingsCategoryColumn {
        SwitchPreference(
            title = stringResource(R.string.speed_in_bits),
            summary = null,
            icon = R.drawable.speed,
            value = uiState.speedBits,
            enabled = enabled,
            onValueChanged = setSpeedBits
        )
        NotificationAccentPreference(
            value = uiState.notificationAccent,
            onValueChanged = setNotificationAccent,
            enabled = enabled,
        )
    }
}

@Composable
private fun NotificationAccentPreference(
    value: NotificationAccent,
    onValueChanged: (NotificationAccent) -> Unit,
    enabled: Boolean,
) {
    Column(
        modifier = Modifier
            .card()
            .enabledAlpha(enabled)
            .padding(8.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.palette), contentDescription = null)
            }
            Text(
                modifier = Modifier.padding(),
                text = stringResource(R.string.background_color),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(0.dp))
        Row {
            NotificationAccentButton(
                color = NotificationAccent.Default,
                value = value,
                shape = gridItemShape(0, 2, 1),
                onValueChanged = onValueChanged,
                enabled = enabled
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NotificationAccentButton(
                color = NotificationAccent.Primary,
                value = value,
                shape = gridItemShape(2, 4, 2),
                onValueChanged = onValueChanged,
                enabled = enabled
            )
            NotificationAccentButton(
                color = NotificationAccent.Secondary,
                value = value,
                shape = MaterialTheme.shapes.small,
                onValueChanged = onValueChanged,
                enabled = enabled
            )
            NotificationAccentButton(
                color = NotificationAccent.Tertiary,
                value = value,
                shape = gridItemShape(3, 4, 2),
                onValueChanged = onValueChanged,
                enabled = enabled
            )
        }
    }
}


@Composable
private fun RowScope.NotificationAccentButton(
    color: NotificationAccent,
    value: NotificationAccent,
    shape: Shape,
    onValueChanged: (NotificationAccent) -> Unit,
    enabled: Boolean,
){
    val haptic = LocalHapticFeedback.current
    val motionScheme = MaterialTheme.motionScheme
    val selected = value == color
    val label = color.label()
    val borderColor by animateColorAsState(if (selected) color.onColor() else color.onColor().copy(alpha = 0.2f))
    Box(
        modifier = Modifier.weight(1f)
            .height(52.dp)
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .background(color.color(), shape = shape)
            .semantics {
                if (color != NotificationAccent.Default) contentDescription = label
            }
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onValueChanged(color)
                },
            ),
    ) {
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility (
                visible = selected,
                enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                    scaleIn(motionScheme.fastSpatialSpec()) +
                    expandHorizontally(motionScheme.fastSpatialSpec()),
                exit = fadeOut(motionScheme.defaultEffectsSpec()) +
                    scaleOut(motionScheme.fastSpatialSpec()) +
                    shrinkHorizontally(motionScheme.fastSpatialSpec())
            ) {
                Icon(
                    modifier = Modifier.padding(8.dp),
                    painter = painterResource(R.drawable.check_circle),
                    contentDescription = null,
                    tint = color.onColor()
                )
            }
            if (color == NotificationAccent.Default) {
                val font = remember { googleSans(600f) }
                Text(text = label, fontFamily = font, color = color.onColor())
            }
        }
    }
}

@Composable
private fun NotificationAccent.label(): String = stringResource(
    when (this) {
        NotificationAccent.Primary -> R.string.primary
        NotificationAccent.Secondary -> R.string.secondary
        NotificationAccent.Tertiary -> R.string.tertiary
        NotificationAccent.Default -> R.string.default_accent
    }
)

@Composable
private fun NotificationAccent.color(): Color = when (this) {
    NotificationAccent.Primary -> MaterialTheme.colorScheme.primaryContainer
    NotificationAccent.Secondary -> MaterialTheme.colorScheme.secondaryContainer
    NotificationAccent.Tertiary -> MaterialTheme.colorScheme.tertiaryContainer
    NotificationAccent.Default -> MaterialTheme.colorScheme.surface
}

@Composable
private fun NotificationAccent.onColor(): Color = when (this) {
    NotificationAccent.Primary -> MaterialTheme.colorScheme.onPrimaryContainer
    NotificationAccent.Secondary -> MaterialTheme.colorScheme.onSecondaryContainer
    NotificationAccent.Tertiary -> MaterialTheme.colorScheme.onTertiaryContainer
    NotificationAccent.Default -> MaterialTheme.colorScheme.onSurface
}

@Composable
fun highIconButtonColors(): IconButtonColors {
    return IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NotificationTypeSelector(
    selected: SpeedNotificationType,
    onSelect: (SpeedNotificationType) -> Unit,
    enabled: Boolean,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val font = remember { googleSans(600f) }
    val types = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) SpeedNotificationType.entries
        else SpeedNotificationType.entries.filter { it != SpeedNotificationType.Live }
    }
    val pagerState = rememberPagerState(
        initialPage = types.indexOf(selected).coerceAtLeast(0),
        pageCount = { types.size },
    )
    var ignoreSelection by remember { mutableStateOf(false) }

    LaunchedEffect(selected) {
        val index = types.indexOf(selected)
        if (index >= 0 && index != pagerState.currentPage && !ignoreSelection) {
            pagerState.scrollToPage(index)
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val type = types.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        if (type != selected) {
            onSelect(type)
            ignoreSelection = true
        }
    }

    Column(
        modifier = Modifier
            .card()
            .enabledAlpha(enabled)
    ) {
        HorizontalPager(
            modifier = Modifier.fillMaxWidth(),
            state = pagerState,
            pageSize = PageSize.Fill,
            userScrollEnabled = enabled,
        ) { page ->
            NotificationTypeCard(type = types[page])
        }
        val type = types[pagerState.currentPage]
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                enabled = enabled && pagerState.currentPage != 0,
                colors = highIconButtonColors(),
            ) {
                Icon(
                    modifier = Modifier.padding(8.dp),
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.go_back)
                )
            }
            Text(
                modifier = Modifier.width(92.dp),
                text = type.label(),
                fontFamily = font,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                enabled = enabled && pagerState.currentPage != pagerState.pageCount - 1,
                colors = highIconButtonColors(),
            ) {
                Icon(painterResource(R.drawable.arrow_forward), stringResource(R.string.go_forward))
            }
        }
    }

    SlideAnimatedVisibility(types[pagerState.currentPage] == SpeedNotificationType.Live && enabled) {
        Column {
            Spacer(Modifier.height(4.dp))
            InfoCard(
                title = stringResource(R.string.info),
                description = stringResource(R.string.live_speed_notification_warning),
                icon = R.drawable.info,
            )
        }
    }
}

@Composable
private fun NotificationTypeCard(
    type: SpeedNotificationType,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(92.dp + 32.dp * 2),
        contentAlignment = Alignment.Center,
    ) {
        when (type) {
            SpeedNotificationType.Classic -> SpeedIconPreview(Modifier.size(92.dp))
            SpeedNotificationType.Split -> SeparateSpeedIconPreview(Modifier.size(92.dp))
            SpeedNotificationType.Live -> {
                LiveNotificationHelpButton(Modifier.align(Alignment.TopEnd))
                LiveNotificationPreview()
            }
        }
    }
}

@Composable
private fun LiveNotificationHelpButton(
    modifier: Modifier = Modifier,
) {
    val activity = LocalActivity.current
    IconButton(
        modifier = modifier.padding(4.dp),
        colors = highIconButtonColors(),
        onClick = {
            openLink(
                activity,
                "https://github.com/leekleak/traffic-light/wiki/Troubleshooting#notifications"
            )
        },
    ) {
        Icon(painterResource(R.drawable.help), stringResource(R.string.help))
    }
}

@Composable
private fun SpeedNotificationType.label(): String = stringResource(
    when (this) {
        SpeedNotificationType.Classic -> R.string.notification_type_classic
        SpeedNotificationType.Split -> R.string.notification_type_split
        SpeedNotificationType.Live -> R.string.notification_type_live
    }
)

@Composable
@ScreenPreview
private fun NotificationScreenPreview() {
    val backStack = rememberNavBackStack()
    NotificationScreen(
        navigator = Navigator(backStack),
        uiState = NotificationScreenUiState(),
        setNotification = {},
        setNotificationType = {},
        setSpeedBits = {},
        setNotificationAccent = {},
    )
}
