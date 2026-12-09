package com.leekleak.trafficlight.charts.model

import androidx.compose.runtime.Stable

data class ScrollableBarMeta(
    val label: String? = null,
    val highlight: Boolean = false,
    val monthLabel: String? = null,
)

data class BarValue(
    val y1: Long = 0L,
    val y2: Long = 0L,
) {
    val total: Long get() = y1 + y2
}

@Stable
interface ScrollableBarSource {
    val count: Int
    fun meta(index: Int): ScrollableBarMeta
    fun value(index: Int): BarValue?
    fun request(range: IntRange)
}
