package com.leekleak.trafficlight.services.overlay

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope

interface OverlayContent {
    fun start(scope: CoroutineScope)
    fun stop()
    fun close() {}

    @Composable
    fun Content()
}
