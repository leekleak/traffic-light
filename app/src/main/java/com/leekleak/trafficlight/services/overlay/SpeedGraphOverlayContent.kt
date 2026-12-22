package com.leekleak.trafficlight.services.overlay

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leekleak.core.charts.SpeedGraph
import com.leekleak.core.ui.theme.LocalSpeedInBits
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.formatted
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.database.TrafficSnapshotManager
import com.leekleak.trafficlight.ui.tools.overlay.GraphOverlaySize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val HISTORY_SECONDS = 20

class SpeedGraphOverlayContent(
    private val trafficSnapshotManager: TrafficSnapshotManager,
    private val appPreferenceRepo: AppPreferenceRepo,
) : OverlayContent {
    private var samplingJob: Job? = null

    private var history by mutableStateOf(emptyList<Float>())
    private var speed by mutableLongStateOf(0L)

    override fun start(scope: CoroutineScope) {
        if (samplingJob?.isActive == true) return
        samplingJob = scope.launch {
            trafficSnapshotManager.speedFlow().drop(1).collect { snapshot ->
                speed = snapshot.total
                history = (history + snapshot.total.toFloat()).takeLast(HISTORY_SECONDS)
            }
        }
    }

    override fun stop() {
        samplingJob?.cancel()
        history = emptyList()
        speed = 0L
    }

    override fun close() {
        trafficSnapshotManager.close()
    }

    @Composable
    override fun Content() {
        val size by appPreferenceRepo.overlayGraphSize.collectAsState(GraphOverlaySize.Medium)
        SpeedGraphOverlay(speed = speed, history = history, size = size)
    }
}

@Composable
fun SpeedGraphOverlay(speed: Long, history: List<Float>, size: GraphOverlaySize) {
    Column(modifier = Modifier.size(width = size.width, height = size.height)) {
        Text(
            modifier = Modifier
                .align(AbsoluteAlignment.Right)
                .padding(start = 12.dp, top = 8.dp, end = 12.dp),
            text = DataSize(speed).formatted(speed = true, inBits = LocalSpeedInBits.current),
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.onSurface,
        )
        SpeedGraph(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            data = history,
            width = HISTORY_SECONDS - 1,
            graphColor = colorScheme.primary,
            alignRight = true,
        )
    }
}
