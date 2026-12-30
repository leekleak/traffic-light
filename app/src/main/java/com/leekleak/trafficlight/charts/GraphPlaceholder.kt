package com.leekleak.trafficlight.charts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.leekleak.core.ui.components.SlideAnimatedVisibility
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun GraphPlaceholder(
    modifier: Modifier = Modifier,
    @StringRes textRes: Int,
) {
    // Delayed so that it doesn't flash while the data is still loading.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500.milliseconds)
        visible = true
    }

    Box(modifier) {
        SlideAnimatedVisibility(
            modifier = Modifier.align(Alignment.Center),
            visible = visible,
        ) {
            Text(
                text = stringResource(textRes),
                textAlign = TextAlign.Center,
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
