package com.leekleak.trafficlight.database

import android.content.Context
import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Ignore
import androidx.room3.PrimaryKey
import com.leekleak.core.R
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.DataSizeUnit
import com.leekleak.core.util.fromTimestamp
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.model.NetworkUsageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.min

@Serializable
data class DataPlanSnapshot(
    val mainDataUsed: Long = 0,
    val mainDataSizeUnit: DataSizeUnit = DataSizeUnit.GB,
    val extras: List<DataPlanExtra> = emptyList(),
    val computedAt: Long = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DataPlanSnapshot) return false

        return mainDataUsed == other.mainDataUsed &&
            mainDataSizeUnit == other.mainDataSizeUnit &&
            extras == other.extras
    }

    override fun hashCode(): Int {
        var result = mainDataUsed.hashCode()
        result = 31 * result + mainDataSizeUnit.hashCode()
        result = 31 * result + extras.hashCode()
        return result
    }
}

sealed interface PlanSubscriber {
    val id: String?

    data object AnySim : PlanSubscriber {
        override val id: String? = null
    }

    data class Sim(override val id: String) : PlanSubscriber
}

@Serializable
@Entity
data class DataPlan(
    @PrimaryKey
    val hashedSubscriberID: String,

    @ColumnInfo val encryptedSubscriberID: String,

    @ColumnInfo val simIndex: Int = -1,
    @ColumnInfo val carrierName: String = "",
    @ColumnInfo val configured: Boolean = false,

    @ColumnInfo val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo val startDate: Long = LocalDate.now().withDayOfMonth(1).atStartOfDay().toTimestamp(),
    @ColumnInfo val interval: TimeInterval = TimeInterval.MONTH,
    @ColumnInfo val intervalMultiplier: Int = 1, // Intended only for use when TimeInterval.DAY. Otherwise should be ignored.
    @ColumnInfo val recurring: Boolean = false,

    @ColumnInfo val excludedApps: List<Int> = listOf(),

    @ColumnInfo val notification: Boolean = false,
    @ColumnInfo val liveNotification: Boolean = false,

    @ColumnInfo val budgetWarning: Boolean = false,
    @ColumnInfo val safetyWarning: Boolean = false,

    @ColumnInfo val lastSafetyState: Int = -1,
    @ColumnInfo val budgetOvershotNotified: Boolean = false,

    @ColumnInfo val mainDataSize: DataSize = DataSize(0),
    @ColumnInfo val mainDataSizeUnit: DataSizeUnit = DataSizeUnit.GB,
    @ColumnInfo val mainDataUsed: Long = 0,
    @ColumnInfo val mainStartStamp: Long = startDate,
    @ColumnInfo val mainExpiryStamp: Long = Long.MAX_VALUE,

    @ColumnInfo val extras: List<DataPlanExtra> = listOf(),
    @ColumnInfo val lastUpdateStamp: Long = 0,
    /**
     * Customization
     */
    @ColumnInfo val uiBackground: Int = if (simIndex != -1) simIndex + 1 else 0,
    @ColumnInfo val uiColor: Int = 0,
    @ColumnInfo val note: String = "",
) {
    init {
        require(intervalMultiplier > 0) {
            "intervalMultiplier must be positive, got $intervalMultiplier"
        }
    }
    
    @get:Ignore
    val subscriber: PlanSubscriber? by lazy {
        when (val decrypted = CryptoManager.decrypt(encryptedSubscriberID)) {
            null -> null
            NULL_SUBSCRIBER -> PlanSubscriber.AnySim
            else -> PlanSubscriber.Sim(decrypted)
        }
    }

    fun getRemainingDuration(now: LocalDateTime = LocalDateTime.now()): Duration =
        Duration.between(now, getStartDate(next = true, at = now))

    fun resetString(context: Context): String {
        val remaining = getRemainingDuration()
        val minutes = remaining.toMinutes().coerceAtLeast(0L)
        val minutesInHour = 60L
        val minutesInDay = 24 * minutesInHour

        return if (minutes < minutesInDay) {
            val hours = ((minutes + minutesInHour - 1) / minutesInHour).coerceAtLeast(1L)
            if (hours >= 24) {
                context.resources.getQuantityString(R.plurals.resets_in_days, 1, 1)
            } else {
                context.resources.getQuantityString(R.plurals.resets_in_hours, hours.toInt(), hours)
            }
        } else {
            val days = ((minutes + minutesInDay - 1) / minutesInDay).toInt()
            context.resources.getQuantityString(R.plurals.resets_in_days, days, days)
        }
    }

    fun getStartDate(next: Boolean = false, at: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val index = periodIndexAt(at)
        return periodBoundary(if (next) index + 1 else index)
    }

    private fun calculateNextReset(from: Long): Long =
        periodBoundary(periodIndexAt(fromTimestamp(from)) + 1).toTimestamp()

    private fun periodBoundary(index: Long): LocalDateTime {
        val anchor = fromTimestamp(startDate)
        return when (interval) {
            TimeInterval.MONTH -> anchor.plusMonths(index)
            TimeInterval.DAY -> anchor.plusDays(index * intervalMultiplier)
        }
    }
    
    private fun periodIndexAt(at: LocalDateTime): Long {
        val anchor = fromTimestamp(startDate)
        var index = when (interval) {
            TimeInterval.MONTH -> ChronoUnit.MONTHS.between(anchor, at)
            TimeInterval.DAY -> ChronoUnit.DAYS.between(anchor, at) / intervalMultiplier
        }
        while (periodBoundary(index) > at) index--
        while (periodBoundary(index + 1) <= at) index++
        return index
    }

    suspend fun updateUsage(networkUsageManager: NetworkUsageManager, at: LocalDateTime): DataPlan? = withContext(Dispatchers.Default) {
        computeUpdatedPlan(networkUsageManager, at)
    }

    suspend fun updateUsageAndSnapshot(networkUsageManager: NetworkUsageManager, at: LocalDateTime): Pair<DataPlan, DataPlanSnapshot>? {
        val updatedPlan = updateUsage(networkUsageManager, at) ?: return null
        val snapshot = updatedPlan.buildSnapshot(networkUsageManager, at) ?: return null
        return updatedPlan to snapshot
    }

    suspend fun getUsageSnapshot(networkUsageManager: NetworkUsageManager, at: LocalDateTime): DataPlanSnapshot? =
        updateUsageAndSnapshot(networkUsageManager, at)?.second

    private suspend fun computeUpdatedPlan(networkUsageManager: NetworkUsageManager, at: LocalDateTime): DataPlan? {
        val subscriber = subscriber ?: return null
        var plan = this
        val now = at.toTimestamp()

        val currentStart = plan.getStartDate(next = false, at = at).toTimestamp()
        val currentEnd = plan.getStartDate(next = true, at = at).toTimestamp()

        if (plan.lastUpdateStamp == 0L) {
            plan = plan.copy(lastUpdateStamp = currentStart)
        }

        if (plan.mainExpiryStamp == Long.MAX_VALUE || plan.mainExpiryStamp == 0L) {
            plan = plan.copy(mainStartStamp = currentStart, mainExpiryStamp = currentEnd)
        }

        val lastBucketEnd = networkUsageManager.lastFinishedBucketEnd(
            queryIndex = DataType.Mobile.queryIndices.single(),
            subscriberId = subscriber.id,
            startStamp = plan.lastUpdateStamp,
            now = now,
        ) ?: return null

        val timelineEnd = maxOf(lastBucketEnd, currentStart)

        if (timelineEnd > plan.lastUpdateStamp) {
            val stamps = mutableSetOf(plan.lastUpdateStamp, timelineEnd)
            for (extra in plan.extras) {
                if (!extra.expired) {
                    if (extra.startStamp in (plan.lastUpdateStamp + 1)..<timelineEnd) {
                        stamps.add(extra.startStamp)
                    }
                    if (extra.expiryStamp in (plan.lastUpdateStamp + 1)..<timelineEnd) {
                        stamps.add(extra.expiryStamp)
                    }
                }
            }

            var nextReset = plan.mainExpiryStamp
            while (nextReset in plan.lastUpdateStamp..timelineEnd) {
                stamps.add(nextReset)
                nextReset = plan.calculateNextReset(nextReset)
            }

            val sortedStamps = stamps.sorted()

            for (i in 0 until sortedStamps.size - 1) {
                plan = plan.processInterval(networkUsageManager, sortedStamps[i], sortedStamps[i + 1]) ?: return null
            }

            plan = plan.copy(lastUpdateStamp = timelineEnd)
        }

        return plan.markExpiredExtras(now)
    }

    private fun markExpiredExtras(now: Long): DataPlan = copy(
        extras = extras.map { extra ->
            if (!extra.expired && extra.expiryStamp <= now) {
                extra.copy(expired = true)
            } else {
                extra
            }
        }
    )

    private suspend fun buildSnapshot(networkUsageManager: NetworkUsageManager, at: LocalDateTime): DataPlanSnapshot? {
        val now = at.toTimestamp()
        val usage = getVolatileUsage(networkUsageManager, at) ?: return null
        val current = distributeUsage(usage, lastUpdateStamp, now)

        return DataPlanSnapshot(
            mainDataUsed = current.mainDataUsed,
            mainDataSizeUnit = mainDataSizeUnit,
            extras = current.extras,
            computedAt = now
        )
    }

    /**
     * Undoes what a snapshot adds, so that the next snapshot shows exactly the usage this plan has now.
     *
     * Everything is taken from the first extra with room left (or the main plan), even if that makes its
     * usage negative, because that is where the snapshot will put all of it back.
     */
    suspend fun withoutVolatileUsage(networkUsageManager: NetworkUsageManager, at: LocalDateTime): DataPlan? {
        val usage = getVolatileUsage(networkUsageManager, at) ?: return null
        val receiver = activeExtraIndices(lastUpdateStamp, at.toTimestamp()).firstOrNull { extras[it].dataRemaining > 0L }
            ?: return copy(mainDataUsed = mainDataUsed - usage)
        return copy(
            extras = extras.mapIndexed { idx, extra ->
                if (idx == receiver) extra.copy(dataUsed = extra.dataUsed - usage) else extra
            }
        )
    }

    private suspend fun getVolatileUsage(networkUsageManager: NetworkUsageManager, at: LocalDateTime): Long? {
        if (at.toTimestamp() <= lastUpdateStamp) return 0L
        val tomorrow = at.toLocalDate().plusDays(1).toTimestamp()
        return getFilteredUsage(networkUsageManager, lastUpdateStamp, tomorrow)
    }

    private suspend fun processInterval(networkUsageManager: NetworkUsageManager, start: Long, end: Long): DataPlan? {
        var plan = this
        var currentStart = start
        while (end > plan.mainExpiryStamp || (currentStart < plan.mainExpiryStamp && end == plan.mainExpiryStamp)) {
            val usageBeforeReset = plan.getFilteredUsage(networkUsageManager, currentStart, plan.mainExpiryStamp) ?: return null
            plan = plan.distributeUsage(usageBeforeReset, currentStart, plan.mainExpiryStamp)

            val nextExpiry = plan.calculateNextReset(plan.mainExpiryStamp)
            if (plan.recurring) {
                val remaining = plan.mainDataSize.byteValue - plan.mainDataUsed
                if (remaining > 0) {
                    plan = plan.copy(
                        extras = plan.extras + DataPlanExtra(
                            dataAmount = DataSize(remaining),
                            unit = plan.mainDataSizeUnit,
                            startStamp = plan.mainExpiryStamp,
                            expiryStamp = nextExpiry
                        )
                    )
                }
            }
            plan = plan.copy(
                extras = plan.extras.filter { it.expiryStamp > plan.mainExpiryStamp },
                mainDataUsed = 0,
                mainStartStamp = plan.mainExpiryStamp,
                mainExpiryStamp = nextExpiry
            )
            currentStart = plan.mainStartStamp
        }

        if (end > currentStart) {
            val usage = plan.getFilteredUsage(networkUsageManager, currentStart, end) ?: return null
            plan = plan.distributeUsage(usage, currentStart, end)
        }
        return plan
    }

    private fun distributeUsage(usage: Long, start: Long, end: Long): DataPlan {
        var usageToDistribute = usage

        val updatedExtras = extras.toMutableList()
        for (idx in activeExtraIndices(start, end)) {
            val extra = updatedExtras[idx]
            val used = min(extra.dataRemaining, usageToDistribute)
            usageToDistribute -= used
            updatedExtras[idx] = extra.copy(dataUsed = extra.dataUsed + used)
        }
        return copy(
            mainDataUsed = mainDataUsed + usageToDistribute,
            extras = updatedExtras
        )
    }

    private fun activeExtraIndices(start: Long, end: Long): List<Int> =
        extras.indices
            .filter { extras[it].startStamp <= start && extras[it].expiryStamp >= end }
            .sortedBy { extras[it].expiryStamp }

    private suspend fun getFilteredUsage(networkUsageManager: NetworkUsageManager, start: Long, end: Long): Long? {
        val subscriber = subscriber ?: return null
        val usageData = networkUsageManager.getNetworkDataForType(start, end, subscriber.id, DataType.Mobile) ?: return null
        return usageData.filter { !excludedApps.contains(it.uid) }.sumOf { it.total }
    }

    companion object {
        const val NULL_SUBSCRIBER = "__shizuku_disabled_sim_fallback__"
    }
}
