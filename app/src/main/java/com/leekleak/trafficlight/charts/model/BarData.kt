package com.leekleak.trafficlight.charts.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable

data class ScrollableBarData(
    val label: String? = null,
    val highlight: Boolean = false,
    val monthLabel: String? = null,
    val y1: Long = 0L,
    val y2: Long = 0L
) {
    operator fun plus(other: ScrollableBarData): ScrollableBarData {
        return this.copy(
            y1 = this.y1 + other.y1,
            y2 = this.y2 + other.y2
        )
    }
}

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

@Immutable
class StaticBarSource(data: List<ScrollableBarData>) : ScrollableBarSource {
    private val metas = data.map { ScrollableBarMeta(it.label, it.highlight, it.monthLabel) }
    private val values = data.map { BarValue(it.y1, it.y2) }
    override val count: Int = data.size
    override fun meta(index: Int): ScrollableBarMeta = metas[index]
    override fun value(index: Int): BarValue = values[index]
    override fun request(range: IntRange) = Unit
}
