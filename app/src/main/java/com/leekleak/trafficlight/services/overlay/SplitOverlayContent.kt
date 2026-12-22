package com.leekleak.trafficlight.services.overlay

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.theme.LocalSpeedInBits
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.formatted
import com.leekleak.core.util.formattedParts
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.TrafficSnapshotManager
import com.leekleak.trafficlight.ui.tools.overlay.DEFAULT_OVERLAY_SPACING
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class SplitOverlayContent(
    private val trafficSnapshotManager: TrafficSnapshotManager,
    private val appPreferenceRepo: AppPreferenceRepo,
) : OverlayContent {
    override val portraitOnly: Flow<Boolean> = appPreferenceRepo.overlayPortraitOnly

    private var samplingJob: Job? = null

    private var up by mutableLongStateOf(0L)
    private var down by mutableLongStateOf(0L)

    override fun start(scope: CoroutineScope) {
        if (samplingJob?.isActive == true) return
        samplingJob = scope.launch {
            trafficSnapshotManager.speedFlow().drop(1).collect { snapshot ->
                up = snapshot.up
                down = snapshot.down
            }
        }
    }

    override fun stop() {
        samplingJob?.cancel()
        up = 0L
        down = 0L
    }

    override fun close() {
        trafficSnapshotManager.close()
    }

    @Composable
    override fun Content() {
        val spacing by appPreferenceRepo.overlaySpacing.collectAsState(DEFAULT_OVERLAY_SPACING)
        val slim by appPreferenceRepo.overlaySlim.collectAsState(false)
        SplitOverlay(up = up, down = down, spacing = spacing.dp, slim = slim)
    }
}

@Composable
fun SplitOverlay(up: Long, down: Long, spacing: Dp, slim: Boolean) {
    Row(
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .width(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SplitOverlaySpeed(
            modifier = Modifier.weight(1f),
            speed = up,
            slim = slim,
            icon = R.drawable.arrow_upward_alt,
            contentDescription = stringResource(R.string.upload),
        )
        SplitOverlaySpeed(
            modifier = Modifier.weight(1f),
            speed = down,
            slim = slim,
            icon = R.drawable.arrow_downward_alt,
            contentDescription = stringResource(R.string.download),
        )
    }
}

@Composable
private fun SplitOverlaySpeed(
    modifier: Modifier,
    speed: Long,
    slim: Boolean,
    @DrawableRes icon: Int,
    contentDescription: String,
) {
    val inBits = LocalSpeedInBits.current
    val text = if (slim) {
        val [whole, fraction, unit] = DataSize(speed).formattedParts(speed = true, inBits = inBits)
        "$whole$fraction${unit.take(1)}"
    } else {
        DataSize(speed).formatted(speed = true, inBits = inBits)
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = colorScheme.onSurface,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.onSurface,
            softWrap = false,
            maxLines = 1,
        )
    }
}
