package com.leekleak.trafficlight.ui.permissions

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes.Companion.Sunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.components.BackAction
import com.leekleak.core.ui.components.HazeScaffold
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.trafficlight.ui.navigation.OverviewKey

private enum class PermissionStep { Usage, Battery }

private const val PERMISSION_COUNT = 2

@Composable
fun UsagePermissionRequest(
    navigator: Navigator,
    uiState: UsagePermissionRequestUiState,
    askUsagePermission: (Activity?) -> Unit,
    openUsagePermissionHelp: (Activity?) -> Unit,
    askBackgroundPermission: (Activity?) -> Unit,
    openBatteryPermissionHelp: (Activity?) -> Unit,
) {
    val activity = LocalActivity.current

    LaunchedEffect(uiState.usagePermission, uiState.backgroundPermission) {
        if (uiState.usagePermission && uiState.backgroundPermission) navigator.setTo(OverviewKey)
    }

    val step = if (!uiState.usagePermission) PermissionStep.Usage else PermissionStep.Battery
    val grantedCount = listOf(uiState.usagePermission, uiState.backgroundPermission).count { it }
    val stepNumber = (grantedCount + 1).coerceAtMost(PERMISSION_COUNT)

    val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    HazeScaffold(
        backAction = BackAction.None,
        hazeState = null,
        scrollState = null,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding = paddingValues.calculateBottomPadding()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = bottomPadding + 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = step,
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        val direction = if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                        slideIntoContainer(direction, slideSpec) + fadeIn(fadeSpec) togetherWith
                            slideOutOfContainer(direction, slideSpec) + fadeOut(fadeSpec)
                    },
                    label = "permission_step",
                ) { currentStep ->
                    when (currentStep) {
                        PermissionStep.Usage -> PermissionPage(
                            icon = R.drawable.query_stats,
                            title = stringResource(R.string.usage_statistics),
                            description = stringResource(R.string.usage_statistics_description),
                            onHelp = { openUsagePermissionHelp(activity) },
                            onGrant = { askUsagePermission(activity) },
                        )
                        PermissionStep.Battery -> PermissionPage(
                            icon = R.drawable.battery,
                            title = stringResource(R.string.battery_optimization),
                            description = stringResource(R.string.battery_optimization_description),
                            onHelp = { openBatteryPermissionHelp(activity) },
                            onGrant = { askBackgroundPermission(activity) },
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.step_of, stepNumber, PERMISSION_COUNT),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPadding + 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionPage(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    onHelp: () -> Unit,
    onGrant: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(124.dp)
                .clip(Sunny.toShape())
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(62.dp),
                painter = painterResource(icon),
                tint = MaterialTheme.colorScheme.onPrimary,
                contentDescription = null,
            )
        }
        Column(
            modifier = Modifier.padding(top = 26.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                colors = ButtonDefaults.filledTonalButtonColors(),
                onClick = onHelp,
            ) {
                Row(
                    Modifier.padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.help),
                        contentDescription = null,
                    )
                    Text(stringResource(R.string.help))
                }
            }
            Button(
                colors = ButtonDefaults.buttonColors(),
                onClick = onGrant,
            ) {
                Row(
                    Modifier.padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.grant),
                        contentDescription = null,
                    )
                    Text(stringResource(R.string.grant))
                }
            }
        }
    }
}
