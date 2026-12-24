package com.leekleak.trafficlight.ui.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.SnapPosition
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.CategoryTitleText
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.components.InfoCard
import com.leekleak.core.ui.components.MiniCard
import com.leekleak.core.ui.components.MiniCardState
import com.leekleak.core.ui.components.SettingsCategoryRow
import com.leekleak.core.ui.components.ShizukuStoppedTag
import com.leekleak.core.ui.components.TrendCard
import com.leekleak.core.ui.components.gridItemShape
import com.leekleak.core.ui.navigation.LocalNavigationBarPadding
import com.leekleak.core.ui.navigation.useTwoPaneLayout
import com.leekleak.core.ui.theme.LocalSizeMetric
import com.leekleak.core.util.DataSize
import com.leekleak.trafficlight.charts.ActivityDay
import com.leekleak.trafficlight.charts.ActivityGraph
import com.leekleak.trafficlight.charts.AppGraph
import com.leekleak.trafficlight.charts.ExtraGraph
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataPlan
import com.leekleak.trafficlight.database.DataPlanSnapshot
import kotlinx.coroutines.launch

@Composable
fun DataPlans(
    uiState: DataPlansUiState,
    initialPlanHash: String?,
    selectDataPlan: (DataPlan?) -> Unit,
    grantShizuku: () -> Unit,
    goToPlanConfig: (DataPlan) -> Unit,
    refresh: () -> Unit,
) {
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }

    val initialSelectionApplied = rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.activePlans, initialPlanHash) {
        if (initialSelectionApplied.value || initialPlanHash == null) return@LaunchedEffect
        val plan = uiState.activePlans.find { it.hashedSubscriberID == initialPlanHash }
            ?: return@LaunchedEffect
        initialSelectionApplied.value = true
        selectDataPlan(plan)
    }

    val twoPane = useTwoPaneLayout()

    HazeScaffold(
        title = stringResource(R.string.data_plans),
        scrollState = null,
        backAction = BackAction.None,
        extraPadding = LocalNavigationBarPadding.current,
        actions = {
            if (uiState.showShizukuNotRunning) ShizukuStoppedTag()
        },
    ) { paddingValues ->
        if (twoPane) {
            DataPlansTwoPane(
                paddingValues = paddingValues,
                uiState = uiState,
                selectDataPlan = selectDataPlan,
                grantShizuku = grantShizuku,
                goToPlanConfig = goToPlanConfig,
            )
        } else {
            DataPlansSinglePane(
                paddingValues = paddingValues,
                initialPlanHash = initialPlanHash,
                uiState = uiState,
                selectDataPlan = selectDataPlan,
                grantShizuku = grantShizuku,
                goToPlanConfig = goToPlanConfig,
            )
        }
    }
}

@Composable
private fun DataPlansSinglePane(
    paddingValues: PaddingValues,
    initialPlanHash: String?,
    uiState: DataPlansUiState,
    selectDataPlan: (DataPlan?) -> Unit,
    grantShizuku: () -> Unit,
    goToPlanConfig: (DataPlan) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val startPadding = paddingValues.calculateStartPadding(layoutDirection)
    val endPadding = paddingValues.calculateEndPadding(layoutDirection)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = paddingValues.calculateTopPadding(),
            bottom = paddingValues.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (uiState.activePlans.isNotEmpty() || uiState.showShizukuHint) {
            item(key = "plans") {
                DataPlanPager(
                    initialPlanHash = initialPlanHash,
                    startPadding = startPadding + 8.dp,
                    endPadding = endPadding + 8.dp,
                    uiState = uiState,
                    selectDataPlan = selectDataPlan,
                    grantShizuku = grantShizuku
                )
            }
        }
        dataPlanInsights(
            uiState = uiState,
            onConfigurePlan = goToPlanConfig,
            horizontalPadding = PaddingValues(start = startPadding, end = endPadding)
        )
    }
}

@Composable
private fun DataPlansTwoPane(
    paddingValues: PaddingValues,
    uiState: DataPlansUiState,
    selectDataPlan: (DataPlan?) -> Unit,
    grantShizuku: () -> Unit,
    goToPlanConfig: (DataPlan) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = paddingValues.calculateStartPadding(layoutDirection),
                end = paddingValues.calculateEndPadding(layoutDirection),
            ),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.activePlans, key = { it.hashedSubscriberID }) { plan ->
                val planSnapshot = uiState.planSnapshots[plan]
                Box(Modifier.animateItem()) {
                    DataPlanCard(
                        plan = plan,
                        planSnapshot = planSnapshot,
                        selected = plan == uiState.selectedPlan
                    ) { selectDataPlan(plan) }
                }
            }
            if (uiState.showShizukuHint) {
                item(key = "shizuku_hint") {
                    ShizukuHintCard(
                        onGrant = grantShizuku,
                        shizukuRunning = uiState.shizukuRunning,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            dataPlanInsights(uiState = uiState, onConfigurePlan = goToPlanConfig)
        }
    }
}

@Composable
private fun DataPlanPager(
    initialPlanHash: String?,
    startPadding: Dp,
    endPadding: Dp,
    uiState: DataPlansUiState,
    selectDataPlan: (DataPlan?) -> Unit,
    grantShizuku: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    val activePlans = uiState.activePlans
    val initialPage = activePlans.indexOfFirst { it.hashedSubscriberID == initialPlanHash }
        .takeIf { it >= 0 }
        ?: activePlans.indexOf(uiState.selectedPlan).coerceAtLeast(0)

    val pageCount = activePlans.size + if (uiState.showShizukuHint) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })
    
    LaunchedEffect(pagerState.settledPage) {
        selectDataPlan(activePlans.getOrNull(pagerState.settledPage))
    }

    LaunchedEffect(uiState.selectedPlan) {
        val selectedPlanIndex = activePlans.indexOf(uiState.selectedPlan)
        val onHintCard = pagerState.currentPage >= activePlans.size
        if (!onHintCard && selectedPlanIndex >= 0 && selectedPlanIndex != pagerState.currentPage) {
            pagerState.animateScrollToPage(selectedPlanIndex)
        }
    }

    LaunchedEffect(pageCount) {
        if (pageCount > 0 && pagerState.currentPage >= pageCount) {
            pagerState.scrollToPage(pageCount - 1)
        }
    }

    HorizontalPager(
        modifier = Modifier.height(220.dp),
        state = pagerState,
        contentPadding = PaddingValues(start = startPadding, end = endPadding),
        pageSpacing = 12.dp,
        snapPosition = SnapPosition.Center,
        pageSize = PageSize.Fill
    ) { page ->
        if (page < activePlans.size) {
            val plan = activePlans[page]
            DataPlanCard(
                plan = plan,
                planSnapshot = uiState.planSnapshots[plan],
                selected = page == pagerState.currentPage
            ) {
                scope.launch { pagerState.animateScrollToPage(page) }
            }
        } else {
            ShizukuHintCard(
                onGrant = grantShizuku,
                shizukuRunning = uiState.shizukuRunning
            )
        }
    }
}

@Composable
private fun ShizukuHintCard(
    onGrant: () -> Unit,
    shizukuRunning: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .border(1.5.dp, colorScheme.secondary, MaterialTheme.shapes.large)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            modifier = Modifier.size(32.dp),
            painter = painterResource(R.drawable.sim_card),
            contentDescription = null,
            tint = colorScheme.secondary
        )
        Text(
            text = stringResource(R.string.track_multiple_sim_cards),
            color = colorScheme.secondary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.shizuku_permission_required),
            color = colorScheme.secondary,
            textAlign = TextAlign.Center
        )
        if (!shizukuRunning) {
            Text(
                text = stringResource(R.string.shizuku_stopped),
                color = colorScheme.secondary,
                textAlign = TextAlign.Center
            )
        }
        Button(
            colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.secondary,
                contentColor = colorScheme.onSecondary
            ),
            shape = MaterialTheme.shapes.large,
            enabled = shizukuRunning,
            onClick = onGrant
        ) {
            Text(stringResource(R.string.grant))
        }
    }
}

private fun LazyListScope.dataPlanInsights(
    uiState: DataPlansUiState,
    onConfigurePlan: (DataPlan) -> Unit,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    val plan = uiState.selectedPlan
    val snapshot = uiState.planSnapshots[plan]
    if (plan?.configured == false) configurePlanItem(plan, false, onConfigurePlan, horizontalPadding)
    if (plan != null && snapshot != null) {
        if (plan.note.isNotEmpty()) {
            item(key = "note") {
                Box(Modifier.animateItem().padding(horizontalPadding)) {
                    InfoCard(
                        title = stringResource(R.string.note),
                        description = plan.note,
                        icon = R.drawable.sticky_note_2,
                        backgroundColor = colorScheme.surface
                    )
                }
            }
        }
        if (plan.mainDataSize.byteValue > 0) usageInsights(uiState, horizontalPadding)
        extras(snapshot, horizontalPadding)
        topApps(uiState.topApps, horizontalPadding)
        if (plan.mainDataSize.byteValue > 0) budgetInsights(uiState, horizontalPadding)
        activity(uiState.activityUsage, plan, horizontalPadding)
    }
    if (plan?.configured == true) configurePlanItem(plan, true, onConfigurePlan, horizontalPadding)
}

private fun LazyListScope.configurePlanItem(
    plan: DataPlan,
    configured: Boolean,
    onConfigurePlan: (DataPlan) -> Unit,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    item(key = "configure") {
        val haptic = LocalHapticFeedback.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            val colors = if (!configured) ButtonDefaults.buttonColors()
            else {
                ButtonDefaults.buttonColors(
                    containerColor = colorScheme.surfaceContainer,
                    contentColor = colorScheme.onSurface
                )
            }
            Button(
                modifier = Modifier
                    .padding(horizontalPadding),
                shape = MaterialTheme.shapes.large,
                colors = colors,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onConfigurePlan(plan)
                }
            ) {
                Icon(painterResource(R.drawable.edit), contentDescription = null)
                Text(
                    modifier = Modifier.padding(start = 8.dp),
                    text = stringResource(R.string.configure_plan)
                )
            }
        }
    }
}

private fun LazyListScope.extras(
    snapshot: DataPlanSnapshot,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    val activeExtras = snapshot.extras.filter { !it.expired }
    if (activeExtras.isEmpty()) return

    item(key = "extras") {
        Column(Modifier.animateItem().padding(horizontalPadding)) {
            CategoryTitleText(stringResource(R.string.extras))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activeExtras.chunked(2).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEachIndexed { columnIndex, extra ->
                            val shape = gridItemShape(
                                index = rowIndex * 2 + columnIndex,
                                count = activeExtras.size,
                                columns = 2,
                            )
                            ExtraGraph(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(colorScheme.surfaceContainer, shape),
                                extra = extra,
                                shape = shape,
                            )
                        }
                        repeat(2 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.usageInsights(
    uiState: DataPlansUiState,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    item(key = "usage") {
        Column(Modifier.animateItem().padding(horizontalPadding)) {
            CategoryTitleText(stringResource(R.string.usage))
            SettingsCategoryRow(modifier = Modifier.height(IntrinsicSize.Max)) {
                val dataSafety = uiState.dataSafety
                MiniCard(
                    state = dataSafety,
                    icon = R.drawable.shield,
                    title = stringResource(R.string.safety),
                    tooltipText = stringResource(R.string.safety_tooltip),
                    description = AnnotatedString(
                        when (dataSafety) {
                            MiniCardState.POSITIVE -> stringResource(R.string.safe)
                            MiniCardState.NEUTRAL -> stringResource(R.string.neutral)
                            MiniCardState.NEGATIVE -> stringResource(R.string.unsafe)
                        }
                    )
                )

                TrendCard(
                    trend = uiState.trend,
                )
            }
        }
    }
}

private fun LazyListScope.budgetInsights(
    uiState: DataPlansUiState,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    item(key = "budget") {
        Column(Modifier.animateItem().padding(horizontalPadding)) {
            CategoryTitleText(stringResource(R.string.budget))
            val metric = LocalSizeMetric.current
            SettingsCategoryRow {
                val todayBudget = uiState.budget?.today?.remaining ?: 0L
                val todayString by remember(todayBudget, metric) { derivedStateOf {
                    DataSize(todayBudget).toStringParts(metric = metric)
                } }
                MiniCard(
                    state = MiniCardState.NEUTRAL,
                    icon = R.drawable.today,
                    title = stringResource(R.string.today),
                    description = buildAnnotatedString {
                        withStyle(style = SpanStyle(fontSize = 24.sp)) {
                            append("${todayString.first}${todayString.second}")
                        }
                        withStyle(style = SpanStyle(fontSize = 20.sp)) {
                            append(todayString.third)
                        }
                    }
                )

                val dailyAllowance = uiState.budget?.today?.allowance ?: 0L
                val dailyString by remember(dailyAllowance, metric) { derivedStateOf {
                    DataSize(dailyAllowance).toStringParts(metric = metric)
                } }
                MiniCard(
                    state = MiniCardState.NEUTRAL,
                    icon = R.drawable.calendar_month,
                    title = stringResource(R.string.daily),
                    description = buildAnnotatedString {
                        withStyle(style = SpanStyle(fontSize = 24.sp)) {
                            append("${dailyString.first}${dailyString.second}")
                        }
                        withStyle(style = SpanStyle(fontSize = 20.sp)) {
                            append(dailyString.third)
                        }
                    }
                )
            }
        }
    }
}

private fun LazyListScope.activity(
    days: List<ActivityDay>?,
    plan: DataPlan,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    item(key = "daily_activity") {
        Column(Modifier.animateItem()) {
            Box(Modifier.padding(horizontalPadding)) {
                CategoryTitleText(stringResource(R.string.activity))
            }
            var selectedEpochDay by rememberSaveable(plan.hashedSubscriberID) {
                mutableStateOf<Long?>(null)
            }
            var deselected by rememberSaveable(plan.hashedSubscriberID) {
                mutableStateOf(false)
            }

            LaunchedEffect(days) {
                if (days == null || deselected) return@LaunchedEffect
                val selected = selectedEpochDay
                if (selected == null || days.none { it.date.toEpochDay() == selected }) {
                    selectedEpochDay = days.lastOrNull()?.date?.toEpochDay()
                }
            }

            val selectedDay = days?.firstOrNull { it.date.toEpochDay() == selectedEpochDay }

            ActivityGraph(
                data = days,
                periodStart = plan.getStartDate().toLocalDate().takeIf { plan.configured },
                selectedDate = selectedDay?.date,
                onSelectDate = { date ->
                    deselected = date == null
                    selectedEpochDay = date?.toEpochDay()
                },
                contentPadding = horizontalPadding,
            )
        }
    }
}

private fun LazyListScope.topApps(
    topAppsList: List<AppUsage>?,
    horizontalPadding: PaddingValues = PaddingValues(),
) {
    item(key = "top_apps") {
        Column(Modifier.animateItem().padding(horizontalPadding)) {
            CategoryTitleText(stringResource(R.string.top_apps))
            AppGraph(topAppsList)
        }
    }
}