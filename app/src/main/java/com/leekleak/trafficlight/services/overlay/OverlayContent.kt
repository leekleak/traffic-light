package com.leekleak.trafficlight.services.overlay

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface OverlayContent {
    val portraitOnly: Flow<Boolean> get() = flowOf(false)

    fun start(scope: CoroutineScope)
    fun stop()
    fun close() {}

    @Composable
    fun Content()
}
