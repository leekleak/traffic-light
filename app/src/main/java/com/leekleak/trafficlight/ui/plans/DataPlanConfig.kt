package com.leekleak.trafficlight.ui.plans

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.getSelectedDate
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.leekleak.core.R
import com.leekleak.core.charts.ShapeHelper.randomRoundShape
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.FancyDialog
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.NotificationWarningDialog
import com.leekleak.core.ui.components.SearchField
import com.leekleak.core.ui.components.SettingsCategoryColumn
import com.leekleak.core.ui.components.SlideAnimatedVisibility
import com.leekleak.core.ui.components.categoryTitleSmall
import com.leekleak.core.ui.components.formatSizeValue
import com.leekleak.core.ui.components.gridItemShape
import com.leekleak.core.ui.components.iconToggleButton
import com.leekleak.core.ui.components.parseSizeNumber
import com.leekleak.core.ui.components.preference.IconPreference
import com.leekleak.core.ui.components.preference.Preference
import com.leekleak.core.ui.components.preference.SliderPreference
import com.leekleak.core.ui.components.preference.SwitchPreference
import com.leekleak.core.ui.components.rememberSyncedIntInput
import com.leekleak.core.ui.components.rememberSyncedSizeInput
import com.leekleak.core.ui.components.sizeToBytes
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.core.ui.theme.card
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.ui.theme.googleSansPlan
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.DataSizeUnit
import com.leekleak.core.util.clearFocusOnTap
import com.leekleak.core.util.fromTimestamp
import com.leekleak.core.util.openLink
import com.leekleak.core.util.px
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.charts.ExtraGraph
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanExtra
import com.leekleak.trafficlight.database.TimeInterval
import com.leekleak.trafficlight.model.DataUID
import com.leekleak.trafficlight.model.search
import com.leekleak.trafficlight.ui.theme.backgrounds
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.E
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun DataPlanConfig(
    navigator: Navigator,
    viewModel: DataPlanConfigVM
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val activity = LocalActivity.current

    val newPlan by viewModel.newPlan.collectAsStateWithLifecycle()
    val canEstimate by viewModel.canEstimate.collectAsStateWithLifecycle()
    val dialogs by viewModel.planDialogs.collectAsStateWithLifecycle()

    val showForegroundNotificationWarning by viewModel.showForegroundNotificationWarning.collectAsStateWithLifecycle()
    if (showForegroundNotificationWarning) {
        NotificationWarningDialog(onDismiss = viewModel::hideForegroundNotificationWarning)
    }

    if (dialogs.reset) {
        FancyDialog(
            onDismissRequest = { viewModel.setShowResetDialog(false) },
            title = stringResource(R.string.reset_plan),
            icon = R.drawable.reset_wrench,
            content = {Text(stringResource(R.string.reset_plan_confirmation))},
            actionButton = {
                TextButton(
                    onClick = {
                        viewModel.resetPlan()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        navigator.goBack()
                    }
                ) {
                    Text(stringResource(R.string.reset), color = colorScheme.error)
                }
            }
        )
    }

    val metric = LocalSizeMetric.current

    HazeScaffold(
        modifier = Modifier.clearFocusOnTap(),
        title = stringResource(R.string.configure_plan),
        scrollState = null,
        backAction = BackAction.Normal(navigator),
        actions = {
            IconButton(
                enabled = newPlan.configured,
                onClick = { viewModel.setShowResetDialog(true) }
            ) {
                Icon(
                    painter = painterResource(R.drawable.reset_wrench),
                    contentDescription = stringResource(R.string.reset),
                )
            }
        },
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                    bottom = paddingValues.calculateBottomPadding() + 72.dp,
                )
            ) {
                item {
                    val size by remember(newPlan, metric) { derivedStateOf {
                        newPlan.mainDataSize.getAsUnit(newPlan.mainDataSizeUnit, metric)
                    } }
                    PlanSizeConfig (
                        size = size,
                        unit = newPlan.mainDataSizeUnit,
                        onSizeUpdate = { size ->
                            viewModel.updatePlan { it.copy(mainDataSize = DataSize(size)) }
                        },
                        onUnitUpdate = { unit ->
                            viewModel.updatePlan {
                                it.copy(
                                    mainDataSize = DataSize((size * unit.toBits(if (metric) 1000.0 else 1024.0)).toLong()),
                                    mainDataSizeUnit = unit
                                )
                            }
                        }
                    )
                }
                categoryTitleSmall { stringResource(R.string.type) }
                typeConfig(
                    plan = newPlan,
                ) { plan ->
                    viewModel.updatePlan { plan }
                }
                item {
                    Row(verticalAlignment = Alignment.Bottom) {
                        CategoryTitleSmallText(stringResource(R.string.usage))
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                item {
                    SettingsCategoryColumn {
                        Button(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.small,
                            enabled = canEstimate,
                            onClick = {
                                viewModel.onCalculateUsage()
                                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                            },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.magic),
                                contentDescription = null
                            )
                            Text(
                                modifier = Modifier.padding(start = 8.dp),
                                text = stringResource(R.string.estimate_usage)
                            )
                        }
                        UsageInputPreference(newPlan) { usage -> viewModel.updatePlan { it.copy(mainDataUsed = usage) } }
                        ExtrasConfig(
                            newPlan = newPlan,
                            showAddExtraDialog = dialogs.addExtra,
                            onShowAddExtraDialogChange = viewModel::setShowAddExtraDialog,
                        ) { plan -> viewModel.updatePlan { it.copy(extras = plan.extras) } }
                    }
                }
                categoryTitleSmall { stringResource(R.string.zero_rated_apps) }
                item {
                    val suspiciousApps by viewModel.suspiciousApps.collectAsStateWithLifecycle()

                    val excludedApps by remember { derivedStateOf {
                        suspiciousApps.filter { newPlan.excludedApps.contains(it.uid) }
                    } }
                    val includedApps by remember { derivedStateOf {
                        suspiciousApps.filter { !newPlan.excludedApps.contains(it.uid) }
                    } }

                    Column(
                        modifier = Modifier.clip(MaterialTheme.shapes.large),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                                .card()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val brush = Brush.horizontalGradient(0.95f to Color.Black, 1f to Color.Transparent)
                            AppSelector(
                                uids = excludedApps,
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(brush = brush, blendMode = BlendMode.DstIn)
                                    }
                            ) { uid ->
                                viewModel.updatePlan {
                                    it.copy(excludedApps = it.excludedApps.filter { app -> app != uid })
                                }
                            }
                            FilledIconButton (
                                modifier = Modifier.padding(end = 8.dp),
                                onClick = {
                                    viewModel.setShowAppPicker(!dialogs.appPicker)
                                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.add),
                                    contentDescription = null
                                )
                            }
                        }

                        SlideAnimatedVisibility(dialogs.appPicker, modifier = Modifier.fillMaxWidth()) {
                            val textFieldState = rememberTextFieldState()
                            val searchResults by produceState<List<DataUID>>(initialValue = includedApps, textFieldState.text) {
                                value = includedApps.search(textFieldState.text.toString(), context)
                            }

                            Column {
                                Spacer(Modifier.fillMaxWidth().height(4.dp))
                                Column(
                                    modifier = Modifier.card().padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AppSelector(searchResults, Modifier.fillMaxWidth()) { uid ->
                                        viewModel.updatePlan {
                                            it.copy(
                                                excludedApps = it.excludedApps +
                                                    (includedApps
                                                        .map { app -> app.uid }
                                                        .filter { app -> app == uid })
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                        SearchField(
                                            textFieldState = textFieldState,
                                            placeholder = stringResource(R.string.search),
                                            icon = R.drawable.search
                                        )
                                    }
                                }
                            }
                        }

                    }
                }
                categoryTitleSmall { stringResource(R.string.notification) }
                item {
                    val notificationPermission by viewModel.notificationPermission.collectAsStateWithLifecycle()
                    val notificationPermissionCallback = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (!granted) viewModel.clearPendingNotification()
                    }
                    LaunchedEffect(notificationPermission) {
                        if (notificationPermission) viewModel.onNotificationPermissionGranted()
                    }

                    fun onNotificationValueChanged(
                        enabled: Boolean,
                        pending: PendingNotificationSetting,
                        apply: (Boolean) -> Unit
                    ) {
                        if (enabled && !notificationPermission) {
                            viewModel.onNotificationToggleRequested(pending)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionCallback.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            viewModel.clearPendingNotification()
                            apply(enabled)
                        }
                    }

                    SettingsCategoryColumn {
                        SwitchPreference(
                            title = stringResource(R.string.notification),
                            summary = stringResource(R.string.plan_notification_description),
                            icon = R.drawable.usage_notification,
                            value = newPlan.notification && notificationPermission,
                            onValueChanged = { enabled ->
                                onNotificationValueChanged(
                                    enabled,
                                    PendingNotificationSetting.Foreground,
                                    viewModel::onForegroundNotificationValueChanged
                                )
                            },
                        )
                        SlideAnimatedVisibility(
                            newPlan.notification &&
                                    notificationPermission &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
                        ) {
                            Row(
                                modifier = Modifier.height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SwitchPreference(
                                    modifier = Modifier.weight(1f),
                                    title = stringResource(R.string.live_notification),
                                    icon = R.drawable.app_badging,
                                    value = newPlan.liveNotification && notificationPermission,
                                    onValueChanged = { enabled ->
                                        onNotificationValueChanged(
                                            enabled,
                                            PendingNotificationSetting.Live,
                                            viewModel::onLiveNotificationValueChanged
                                        )
                                    }
                                )
                                IconPreference(
                                    title = stringResource(R.string.help),
                                    icon = R.drawable.help,
                                    onClick = {
                                        openLink(
                                            activity,
                                            "https://github.com/leekleak/traffic-light/wiki/Troubleshooting#notifications"
                                        )
                                    },
                                )
                            }
                        }
                        SwitchPreference(
                            title = stringResource(R.string.budget_overshoot_warning),
                            summary = stringResource(R.string.budget_overshoot_warning_description),
                            icon = R.drawable.warning,
                            value = newPlan.budgetWarning && notificationPermission,
                            enabled = newPlan.mainDataSize.byteValue > 0,
                            onValueChanged = { enabled ->
                                onNotificationValueChanged(
                                    enabled,
                                    PendingNotificationSetting.Budget,
                                    viewModel::onBudgetNotificationValueChanged
                                )
                            }
                        )
                        SwitchPreference(
                            title = stringResource(R.string.safety_status_warning),
                            summary = stringResource(R.string.safety_status_warning_description),
                            icon = R.drawable.shield,
                            value = newPlan.safetyWarning && notificationPermission,
                            enabled = newPlan.mainDataSize.byteValue > 0,
                            onValueChanged = { enabled ->
                                onNotificationValueChanged(
                                    enabled,
                                    PendingNotificationSetting.Safety,
                                    viewModel::onSafetyNotificationValueChanged
                                )
                            }
                        )
                    }
                }
                categoryTitleSmall { stringResource(R.string.notes) }
                item {
                    val noteState = rememberTextFieldState(newPlan.note)
                    LaunchedEffect(noteState.text) {
                        viewModel.updatePlan { it.copy(note = noteState.text.toString()) }
                    }
                    BasicTextField(
                        state = noteState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(colorScheme.surfaceContainer)
                            .padding(12.dp),
                        textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                        cursorBrush = SolidColor(colorScheme.onSurface),
                        decorator = { innerTextField ->
                            if (noteState.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.write_your_note_here),
                                    style = typography.bodyLarge,
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            innerTextField()
                        }
                    )
                }
                categoryTitleSmall { stringResource(R.string.background) }
                item {
                    LazyRow(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .background(colorScheme.surfaceContainer),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        items(backgrounds.size) { i ->
                            BackgroundSelector(i, newPlan) {
                                viewModel.updatePlan { it.copy(uiBackground = i) }
                            }
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding()) {
                val scope = rememberCoroutineScope()
                FloatingActionButton(
                    modifier = Modifier.padding(16.dp),
                    onClick = {
                        scope.launch {
                            viewModel.save()
                            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                            navigator.goBack()
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.save),
                        contentDescription = stringResource(R.string.save)
                    )
                }
            }
        }
    }
}

private fun LazyListScope.typeConfig(
    plan: DataPlan,
    onPlanChange: (plan: DataPlan) -> Unit
) {
    item {
        val haptic = LocalHapticFeedback.current
        SettingsCategoryColumn {
            val interval by remember(plan) { derivedStateOf { plan.interval } }
            val monthlyString = stringResource(R.string.monthly)
            val customString = stringResource(R.string.custom)
            val toggleButtonContainerColors = IconButtonDefaults.iconButtonColors(containerColor = colorScheme.surfaceContainerHighest)
            ButtonGroup(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                expandedRatio = 0.05f,
                overflowIndicator = {},
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                iconToggleButton(
                    selected = interval == TimeInterval.MONTH,
                    text = monthlyString,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.calendar_month),
                            contentDescription = null
                        )
                    },
                    onSelect = {
                        val start = fromTimestamp(plan.startDate)
                        val clampedStart = if (start.dayOfMonth > 28) {
                            start.withDayOfMonth(28).toTimestamp()
                        } else {
                            plan.startDate
                        }
                        onPlanChange(plan.copy(interval = TimeInterval.MONTH, startDate = clampedStart))
                        haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    },
                    weight = 1f,
                    unselectedColors = toggleButtonContainerColors
                )
                iconToggleButton(
                    selected = interval == TimeInterval.DAY,
                    text = customString,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.custom),
                            contentDescription = null
                        )
                    },
                    onSelect = {
                        onPlanChange(plan.copy(interval = TimeInterval.DAY))
                        haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    },
                    weight = 1f,
                    unselectedColors = toggleButtonContainerColors
                )
            }

            val selectedMonthDay = fromTimestamp(plan.startDate).dayOfMonth

            AnimatedContent(interval) { currentInterval ->
                if (currentInterval == TimeInterval.MONTH) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SliderPreference(
                            modifierLabelText = Modifier.width(46.dp),
                            title = stringResource(R.string.reset_day),
                            icon = R.drawable.history_2,
                            value = selectedMonthDay.toLong(),
                            values = remember { (1L..28L).map { it to null } },
                            onValueChanged = {
                                val newDate =
                                    LocalDate.now().withDayOfMonth(it.toInt()).toTimestamp()
                                if (newDate != plan.startDate) {
                                    onPlanChange(plan.copy(startDate = newDate))
                                }
                            }
                        )
                        SwitchPreference(
                            title = stringResource(R.string.rollover),
                            summary = stringResource(R.string.rollover_description),
                            icon = R.drawable.repeat,
                            value = plan.recurring,
                            onValueChanged = { onPlanChange(plan.copy(recurring = it)) }
                        )
                    }
                } else {
                    CustomPlanSetup(
                        newPlan = plan,
                        onChange = { date, time, multiplier ->
                            onPlanChange(
                                plan.copy(
                                    startDate = date.atStartOfDay().toTimestamp() + time.toSecondOfDay() * 1000,
                                    intervalMultiplier = multiplier
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageInputPreference(
    plan: DataPlan,
    onManualUsageChange: (Long) -> Unit,
) {
    val font = remember { googleSans(weight = 600f) }
    val metric = LocalSizeMetric.current
    val haptic = LocalHapticFeedback.current
    val formatter = remember { DecimalFormat("0.##") }
    val numberFormat = remember { NumberFormat.getInstance() }
    var displayUnit by remember {
        val unit = DataSize(plan.mainDataUsed).unit(metric)
        mutableStateOf(if (unit == DataSizeUnit.GB) DataSizeUnit.GB else DataSizeUnit.MB)
    }
    val textFieldState = rememberSyncedSizeInput(
        bytes = plan.mainDataUsed,
        unit = displayUnit,
        metric = metric,
        formatter = formatter,
        numberFormat = numberFormat,
    )

    LaunchedEffect(textFieldState.text) {
        val text = textFieldState.text.toString()
        val parsed = parseSizeNumber(text, numberFormat) ?: return@LaunchedEffect

        if (text != formatSizeValue(plan.mainDataUsed, displayUnit, metric, formatter)) {
            onManualUsageChange(sizeToBytes(parsed, displayUnit, metric))
        }
    }

    Preference(
        title = stringResource(R.string.plan_usage),
        icon = R.drawable.data_usage,
        controls = {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(colorScheme.primaryContainer, MaterialTheme.shapes.medium)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        modifier = Modifier
                            .width(IntrinsicSize.Min)
                            .height(IntrinsicSize.Min)
                            // Manually align text vertically because compose cannot be trusted to do
                            // it without messing up
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val baseline = placeable[FirstBaseline]
                                val capHeight = 22.sp.toPx() * 0.716f // digit height in Google Sans Flex
                                val dy = if (baseline == AlignmentLine.Unspecified) 0
                                         else (placeable.height / 2f - (baseline - capHeight / 2f)).roundToInt()
                                layout(placeable.width, placeable.height) { placeable.place(0, dy) }
                            },
                        state = textFieldState,
                        textStyle = TextStyle(
                            fontFamily = font,
                            color = colorScheme.onPrimaryContainer,
                            fontSize = 22.sp,
                            textAlign = TextAlign.End,
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Button(
                    onClick = {
                        val newUnit =
                            if (displayUnit == DataSizeUnit.GB) DataSizeUnit.MB else DataSizeUnit.GB
                        parseSizeNumber(
                            textFieldState.text.toString(),
                            numberFormat
                        )?.let { value ->
                            onManualUsageChange(sizeToBytes(value, newUnit, metric))
                        }
                        displayUnit = newUnit
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(
                        text = displayUnit.name,
                        fontFamily = font,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    )
}

@Composable
private fun CustomPlanSetup(newPlan: DataPlan, onChange: (date:LocalDate, time: LocalTime, multiplier: Int) -> Unit) {
    val selectedDate = fromTimestamp(newPlan.startDate).toLocalDate()
    val selectedTime = fromTimestamp(newPlan.startDate).toLocalTime()

    val datePickerState = rememberDatePickerState(
        initialSelectedDate = selectedDate,
        selectableDates = PastOrPresentSelectableDates
    )

    val timePickerState = rememberTimePickerState(
        initialHour = selectedTime.hour,
        initialMinute = selectedTime.minute,
    )

    val textFieldState = rememberSyncedIntInput(
        value = newPlan.intervalMultiplier,
        onChange = { onChange(selectedDate, selectedTime, it) },
    )

    fun currentMultiplier(): Int = textFieldState.text.toString().toIntOrNull()?.takeIf { it > 0 } ?: newPlan.intervalMultiplier

    DateAndTimePicker(
        modifier = Modifier.card(),
        selectedDate = selectedDate,
        selectedTime = selectedTime,
        datePickerState = datePickerState,
        timePickerState = timePickerState,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
        onDateSelect = { onChange(it, selectedTime, currentMultiplier()) },
        onTimeSelect = { onChange(selectedDate, it, currentMultiplier()) },
    ) {
        item {
            Column(
                modifier = Modifier.width(IntrinsicSize.Max)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.length), null)
                    Text(stringResource(R.string.length))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(colorScheme.primary)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    BasicTextField(
                        modifier = Modifier.width(IntrinsicSize.Min),
                        state = textFieldState,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        inputTransformation = InputTransformation.maxLengthReject(3),
                        textStyle = typography.titleMediumEmphasized.copy(colorScheme.onPrimary),
                        cursorBrush = SolidColor(colorScheme.onPrimary),
                    )
                    Text(
                        text = stringResource(R.string.days),
                        textAlign = TextAlign.Center,
                        color = colorScheme.onPrimary,
                        style = typography.titleMediumEmphasized
                    )
                }
            }
        }
    }
}

@Composable
private fun DateAndTimePicker(
    modifier: Modifier = Modifier,
    selectedDate: LocalDate?,
    selectedTime: LocalTime?,
    datePickerState: DatePickerState,
    timePickerState: TimePickerState,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onDateSelect: (date: LocalDate) -> Unit,
    onTimeSelect: (time: LocalTime) -> Unit,
    extraItems: LazyListScope.() -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var datePickerVisible by remember { mutableStateOf(false) }
    var timePickerVisible by remember { mutableStateOf(false) }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.day), null)
                    Text(stringResource(R.string.date))
                }
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = { datePickerVisible = true }
                ) {
                    Text(
                        text = selectedDate.toString(),
                        style = typography.titleMediumEmphasized
                    )
                }
            }
        }
        item {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.clock), null)
                    Text(stringResource(R.string.time))
                }
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = { timePickerVisible = true }
                ) {
                    Text(
                        text = selectedTime.toString(),
                        style = typography.titleMediumEmphasized
                    )
                }
            }
        }
        extraItems()
    }
    if (datePickerVisible) {
        DatePickerDialog(
            onDismissRequest = { datePickerVisible = false },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerVisible = false
                        datePickerState.getSelectedDate()?.let { onDateSelect(it) }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    } else if (timePickerVisible) {
        TimePickerDialog(
            onDismissRequest = { timePickerVisible = false },
            title = {},
            confirmButton = {
                Button(
                    onClick = {
                        timePickerVisible = false
                        onTimeSelect(LocalTime.of(timePickerState.hour, timePickerState.minute))
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        ) {
            TimePicker(timePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelector(
    uids: List<DataUID>,
    modifier: Modifier = Modifier,
    onClick: (uid: Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    LazyRow(modifier, contentPadding = PaddingValues(horizontal = 8.dp)) {
        item ("holder") {  }
        items(uids, {it.uid}) {
            TooltipBox(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onClick(it.uid)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    .padding(4.dp),
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    TooltipAnchorPosition.Above,
                    4.dp
                ),
                tooltip = {
                    PlainTooltip { Text(it.getName(context)) }
                },
                state = rememberTooltipState(),
            ) {
                Column(
                    Modifier.width(64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    it.GetIcon(Modifier.size(52.dp))
                    Text(
                        text = it.getName(context),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (uids.isEmpty()) {
            item {
                Text(
                    modifier = Modifier.padding(start = 8.dp),
                    text = stringResource(R.string.no_apps),
                    fontFamily = googleSansPlan(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BackgroundSelector(i: Int, newPlan: DataPlan, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val selected = newPlan.uiBackground == i
    val borderColor by animateColorAsState(if (selected) colorScheme.primary else colorScheme.primaryContainer)
    Box(
        modifier = Modifier
            .width(192.dp)
            .height(128.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(colorScheme.background)
            .border(1.dp, borderColor, MaterialTheme.shapes.medium)
            .clickable {
                onClick()
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            },
    ) {
        backgrounds[i]?.let {
            Image(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer(scaleX = 1.2f, scaleY = 1.2f),
                painter = painterResource(it),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                colorFilter = ColorFilter.tint(colorScheme.primaryContainer)
            )
        }
        AnimatedVisibility(
            modifier = Modifier
                .padding(8.dp)
                .align(Alignment.TopEnd),
            visible = selected,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                scaleOut(MaterialTheme.motionScheme.fastSpatialSpec())
        ) {
            Icon (
                painter = painterResource(R.drawable.checkmark),
                contentDescription = stringResource(R.string.selected_item),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlanSizeConfig(
    size: Double,
    unit: DataSizeUnit,
    onSizeUpdate: (Long) -> Unit,
    onUnitUpdate: (DataSizeUnit) -> Unit
) {
    Box(
        modifier = Modifier
            .height(172.dp * 1.5f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val shape = randomRoundShape().toPath()
        val shapeSizeBase = 172.dp.px
        val shapeColor = colorScheme.primaryContainer
        val scale = remember { Animatable(0f) }
        val haptic = LocalHapticFeedback.current
        val metric = LocalSizeMetric.current

        val shapeTransformed = remember(scale.value) {
            val sizePx = shapeSizeBase * (1 + scale.value)
            val matrix = Matrix().apply {
                scale(sizePx, sizePx)
                translate(-0.5f, -0.5f)
            }
            shape.copy().apply { transform(matrix) }
        }

        val formatter = remember { DecimalFormat("0.###") }
        val numberFormat = remember { NumberFormat.getInstance() }
        val fieldState = rememberTextFieldState("0")

        LaunchedEffect(size) {
            val formatted = formatter.format(size)
            if (fieldState.text.toString() == "0" && fieldState.text.toString() != formatted) {
                fieldState.setTextAndPlaceCursorAtEnd(formatted)
            }
        }

        LaunchedEffect(fieldState.text) {
            val number = parseSizeNumber(fieldState.text.toString(), numberFormat)
            if (number != null) {
                onSizeUpdate((number.toFloat() * unit.toBits(if (metric) 1000.0 else 1024.0)).toLong())
                scale.animateTo(
                    targetValue = (0.75 * (1 - E.pow(-number.toFloat() * 0.1))).toFloat(),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .size(172.dp * (1 + scale.value))
                .drawWithCache {
                    onDrawBehind {
                        rotate(scale.value * 60f, pivot = this.center) {
                            translate(this.size.width / 2, this.size.height / 2) {
                                drawPath(
                                    path = shapeTransformed,
                                    color = shapeColor,
                                )
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                val font = remember { googleSansPlan() }
                BasicTextField(
                    state = fieldState,
                    modifier = Modifier
                        .width(IntrinsicSize.Min)
                        .alignByBaseline(),
                    inputTransformation = InputTransformation {
                        val newText = asCharSequence().toString()
                        if (newText.isEmpty()) {
                            replace(0, length, "0")
                        } else if (newText.length > 1 && newText.startsWith("0") && !newText.contains(".")) {
                            replace(0, 1, "")
                        }
                    }.maxLengthReject(5),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    textStyle = TextStyle(
                        fontFamily = font,
                        fontSize = 64.sp,
                        color = colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.End,
                        textDecoration = TextDecoration.Underline
                    ),
                    cursorBrush = SolidColor(colorScheme.primary),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Text(
                    modifier = Modifier
                        .alignBy { it.measuredHeight }
                        .clip(MaterialTheme.shapes.medium)
                        .background(colorScheme.onPrimaryContainer)
                        .clickable {
                            onUnitUpdate(if (unit == DataSizeUnit.GB) DataSizeUnit.MB else DataSizeUnit.GB)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                    fontFamily = font,
                    fontSize = 24.sp,
                    maxLines = 1,
                    color = colorScheme.primaryContainer,
                    text = unit.name
                )
            }
        }
    }
}

@Composable
private fun ExtrasConfig(
    newPlan: DataPlan,
    showAddExtraDialog: Boolean,
    onShowAddExtraDialogChange: (Boolean) -> Unit,
    onPlanChange: (plan: DataPlan) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var extraPendingDeletion by remember { mutableStateOf<DataPlanExtra?>(null) }

    extraPendingDeletion?.let { pendingExtra ->
        FancyDialog(
            onDismissRequest = { extraPendingDeletion = null },
            title = stringResource(R.string.delete_extra),
            icon = R.drawable.deleted,
            content = { Text(stringResource(R.string.delete_extra_confirmation)) },
            actionButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlanChange(newPlan.copy(extras = newPlan.extras.filter { it.id != pendingExtra.id }))
                        extraPendingDeletion = null
                    }
                ) {
                    Text(stringResource(R.string.delete), color = colorScheme.error)
                }
            }
        )
    }

    val extrasWithAdd = newPlan.extras.map { it as Any? } + listOf(null)
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        extrasWithAdd.chunked(2).forEachIndexed { rowIndex, chunk ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                chunk.forEachIndexed { columnIndex, extra ->
                    val shape = gridItemShape(
                        index = rowIndex * 2 + columnIndex,
                        count = extrasWithAdd.size,
                        columns = 2,
                        hasNeighborAbove = true,
                    )
                    if (extra is DataPlanExtra) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    extraPendingDeletion = extra
                                }
                        ) {
                            ExtraGraph(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colorScheme.surfaceContainer, shape),
                                extra = extra,
                                showOnlyMax = false,
                                shape = shape,
                            )
                        }
                    } else {
                        if (showAddExtraDialog) {
                            AddExtraDialog(
                                onDismiss = { onShowAddExtraDialogChange(false) },
                                onConfirm = { extra ->
                                    onPlanChange(newPlan.copy(extras = newPlan.extras + extra))
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(128.dp)
                                .clip(shape)
                                .background(colorScheme.surfaceContainer)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                    onShowAddExtraDialogChange(true)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.add),
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.add_extra),
                                    style = typography.labelLarge,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (chunk.size == 1) {
                    Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AddExtraDialog(
    onDismiss: () -> Unit,
    onConfirm: (DataPlanExtra) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val metric = LocalSizeMetric.current
    val amountState = rememberTextFieldState("1")
    val usageState = rememberTextFieldState("0")
    val numberFormat = remember { NumberFormat.getInstance() }
    var amountUnit by remember { mutableStateOf(DataSizeUnit.GB) }
    var usageUnit by remember { mutableStateOf(DataSizeUnit.GB) }
    var startDate by remember { mutableLongStateOf(LocalDate.now().toTimestamp()) }
    var expiryDate by remember { mutableLongStateOf(startDate + 30L * 24 * 60 * 60 * 1000) }

    val base = if (metric) 1000.0 else 1024.0
    val amount = parseSizeNumber(amountState.text.toString(), numberFormat)
    val usageText = usageState.text.toString()
    val usage = if (usageText.isBlank()) 0.0 else parseSizeNumber(usageText, numberFormat)
    val amountBytes = amount?.let { (it * amountUnit.toBits(base)).toLong() }
    val usageBytes = usage?.let { (it * usageUnit.toBits(base)).toLong() }
    val amountError = if (amountBytes == null || amountBytes <= 0L) {
        R.string.invalid_extra_amount
    } else {
        null
    }
    val usageError = if (usageBytes == null) {
        R.string.invalid_extra_usage_value
    } else if (amountBytes != null && amountBytes > 0L && usageBytes > amountBytes) {
        R.string.invalid_extra_usage
    } else {
        null
    }
    val expiryError = if (expiryDate <= startDate) R.string.invalid_extra_expiry else null
    val isValid = amountError == null && usageError == null && expiryError == null

    val startDatePickerState = rememberDatePickerState(
        initialSelectedDate = fromTimestamp(startDate).toLocalDate()
    )
    val startTimePickerState = rememberTimePickerState(
        initialHour = fromTimestamp(startDate).hour,
        initialMinute = fromTimestamp(startDate).minute
    )

    val expiryDatePickerState = rememberDatePickerState(
        initialSelectedDate = fromTimestamp(expiryDate).toLocalDate()
    )
    val expiryTimePickerState = rememberTimePickerState(
        initialHour = fromTimestamp(expiryDate).hour,
        initialMinute = fromTimestamp(expiryDate).minute
    )

    FancyDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.add_extra),
        icon = R.drawable.add,
        actionButton = {
            Button(
                enabled = isValid,
                onClick = {
                    if (amountBytes != null && usageBytes != null) {
                        onConfirm(
                            DataPlanExtra(
                                dataAmount = DataSize(amountBytes),
                                unit = amountUnit,
                                dataUsed = usageBytes,
                                startStamp = startDate,
                                expiryStamp = expiryDate,
                                expired = false
                            )
                        )
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.save))
            }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(stringResource(R.string.amount), style = typography.titleMedium, color = colorScheme.tertiary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    state = amountState,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(colorScheme.surfaceContainerHigh)
                        .padding(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                    cursorBrush = SolidColor(colorScheme.onSurface),
                    lineLimits = TextFieldLineLimits.SingleLine
                )
                Button(
                    onClick = {
                        amountUnit = if (amountUnit == DataSizeUnit.GB) DataSizeUnit.MB else DataSizeUnit.GB
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(amountUnit.name)
                }
            }
            amountError?.let { error ->
                Text(
                    text = stringResource(error),
                    style = typography.bodyMedium,
                    color = colorScheme.error
                )
            }

            Text(stringResource(R.string.usage), style = typography.titleMedium, color = colorScheme.tertiary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    state = usageState,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(colorScheme.surfaceContainerHigh)
                        .padding(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                    cursorBrush = SolidColor(colorScheme.onSurface),
                    lineLimits = TextFieldLineLimits.SingleLine
                )
                Button(
                    onClick = {
                        usageUnit = if (usageUnit == DataSizeUnit.GB) DataSizeUnit.MB else DataSizeUnit.GB
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(usageUnit.name)
                }
            }
            usageError?.let { error ->
                Text(
                    text = stringResource(error),
                    style = typography.bodyMedium,
                    color = colorScheme.error
                )
            }

            Text(stringResource(R.string.start), style = typography.titleMedium, color = colorScheme.tertiary)
            DateAndTimePicker(
                selectedDate = fromTimestamp(startDate).toLocalDate(),
                selectedTime = fromTimestamp(startDate).toLocalTime(),
                datePickerState = startDatePickerState,
                timePickerState = startTimePickerState,
                onDateSelect = { date ->
                    val time = fromTimestamp(startDate).toLocalTime()
                    startDate =
                        date.atStartOfDay().toTimestamp() + time.toSecondOfDay() * 1000
                },
                onTimeSelect = { time ->
                    val date = fromTimestamp(startDate).toLocalDate()
                    startDate =
                        date.atStartOfDay().toTimestamp() + time.toSecondOfDay() * 1000
                }
            )

            Text(stringResource(R.string.expiry), style = typography.titleMedium, color = colorScheme.tertiary)
            DateAndTimePicker(
                selectedDate = fromTimestamp(expiryDate).toLocalDate(),
                selectedTime = fromTimestamp(expiryDate).toLocalTime(),
                datePickerState = expiryDatePickerState,
                timePickerState = expiryTimePickerState,
                onDateSelect = { date ->
                    val time = fromTimestamp(expiryDate).toLocalTime()
                    expiryDate =
                        date.atStartOfDay().toTimestamp() + time.toSecondOfDay() * 1000
                },
                onTimeSelect = { time ->
                    val date = fromTimestamp(expiryDate).toLocalDate()
                    expiryDate =
                        date.atStartOfDay().toTimestamp() + time.toSecondOfDay() * 1000
                }
            )
            expiryError?.let { error ->
                Text(
                    text = stringResource(error),
                    style = typography.bodyMedium,
                    color = colorScheme.error
                )
            }
        }
    }
}

object PastOrPresentSelectableDates: SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        return Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= LocalDate.now()
    }

    override fun isSelectableYear(year: Int): Boolean {
        return year <= LocalDate.now().year
    }
}
