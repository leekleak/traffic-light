package com.leekleak.trafficlight.charts

import androidx.compose.runtime.mutableStateMapOf
import com.leekleak.trafficlight.charts.model.BarValue
import com.leekleak.trafficlight.charts.model.ScrollableBarMeta
import com.leekleak.trafficlight.charts.model.ScrollableBarSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class StreamingBarSource(
    private val metas: List<ScrollableBarMeta>,
    private val placeholders: Map<Int, BarValue> = emptyMap(),
    private val maxConcurrency: Int = 8,
    private val fetch: suspend (index: Int) -> BarValue?,
) : ScrollableBarSource {
    private val values = mutableStateMapOf<Int, BarValue>()

    private val requests = Channel<IntRange>(Channel.CONFLATED)

    override val count: Int get() = metas.size
    override fun meta(index: Int): ScrollableBarMeta = metas[index]
    override fun value(index: Int): BarValue? = values[index] ?: placeholders[index]

    fun displayedValues(): Map<Int, BarValue> = placeholders + values

    override fun request(range: IntRange) {
        requests.trySend(range)
    }

    suspend fun run() = coroutineScope {
        val semaphore = Semaphore(maxConcurrency)
        val requested = ConcurrentHashMap.newKeySet<Int>()
        for (range in requests) {
            if (range.isEmpty()) continue
            val center = (range.first + range.last) / 2
            val first = range.first.coerceAtLeast(0)
            val last = range.last.coerceAtMost(count - 1)
            (first..last)
                .filter { it !in values && it !in requested }
                .sortedBy { abs(it - center) }
                .forEach { i ->
                    requested += i
                    launch {
                        semaphore.withPermit {
                            try {
                                val value = fetch(i)
                                if (value != null) values[i] = value else requested -= i
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.e(e)
                                requested -= i
                            }
                        }
                    }
                }
        }
    }
}
