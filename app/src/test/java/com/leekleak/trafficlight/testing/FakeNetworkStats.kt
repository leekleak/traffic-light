package com.leekleak.trafficlight.testing

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.model.AppManager
import com.leekleak.trafficlight.model.DataUIDService
import com.leekleak.trafficlight.model.NetworkUsageManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDateTime

/**
 * A real [NetworkUsageManager] on top of an in-memory usage history.
 *
 * Like Android, usage is stored in two-hour buckets, and a summary that covers only part of a bucket
 * gets a proportional share of it.
 */
class FakeNetworkStats {
    enum class Denial {
        None,
        /** What Android does after usage access is revoked. */
        DeviceTotal,
        EveryQuery,
        ReadingBuckets,
    }

    var denial = Denial.None

    private val entries = mutableListOf<Entry>()

    private val statsManager = mockk<NetworkStatsManager> {
        every { querySummary(any(), any(), any(), any()) } answers {
            throwIfDenied(Denial.EveryQuery)
            val start = thirdArg<Long>()
            val end = arg<Long>(3)
            stats(
                matching(firstArg(), secondArg())
                    .filter { it.uid != null && it.overlap(start, end) > 0L }
                    .groupBy { it.uid to it.state }
                    .map { [_, group] -> total(group, start, end) }
            )
        }
        every { querySummaryForDevice(any(), any(), any(), any()) } answers {
            throwIfDenied(Denial.EveryQuery, Denial.DeviceTotal)
            val total = total(matching(firstArg(), secondArg()), thirdArg(), arg(3))
            NetworkStats.Bucket().also { total.copyTo(it) }
        }
        every { queryDetails(any(), any(), any(), any()) } answers {
            throwIfDenied(Denial.EveryQuery)
            stats(
                matching(firstArg(), secondArg())
                    .filter { it.uid != null && it.start >= thirdArg<Long>() && it.end <= arg<Long>(3) }
                    .sortedBy { it.start }
            )
        }
    }

    private val appManager = mockk<AppManager> {
        coEvery { getAppForUID(any()) } answers { DataUIDService(firstArg()) }
    }

    val networkUsageManager = NetworkUsageManager(statsManager, appManager)

    /** @param uid null for usage by another Android user, which only shows up in device totals. */
    fun record(
        type: DataType,
        at: LocalDateTime,
        upload: Long = 0L,
        download: Long = 0L,
        uid: Int? = 1001,
        state: DataState = DataState.Background,
        subscriberId: String? = null,
    ) {
        val stamp = at.toTimestamp()
        val start = stamp - stamp % BUCKET_MS
        entries += Entry(
            transport = type.queryIndices.single(),
            subscriberId = subscriberId,
            uid = uid,
            state = if (state == DataState.Foreground) NetworkStats.Bucket.STATE_FOREGROUND else NetworkStats.Bucket.STATE_DEFAULT,
            upload = upload,
            download = download,
            start = start,
            end = start + BUCKET_MS,
        )
    }

    private fun throwIfDenied(vararg denials: Denial) {
        if (denial in denials) throw SecurityException("denied")
    }

    private fun matching(transport: Int, subscriberId: String?) =
        entries.filter { it.transport == transport && (subscriberId == null || it.subscriberId == subscriberId) }

    private fun total(group: List<Entry>, start: Long, end: Long) = Entry(
        uid = group.firstOrNull()?.uid,
        state = group.firstOrNull()?.state ?: NetworkStats.Bucket.STATE_ALL,
        upload = group.sumOf { it.upload * it.overlap(start, end) / BUCKET_MS },
        download = group.sumOf { it.download * it.overlap(start, end) / BUCKET_MS },
        start = start,
        end = end,
    )

    private fun stats(buckets: List<Entry>): NetworkStats {
        val remaining = buckets.iterator()
        return mockk(relaxUnitFun = true) {
            every { hasNextBucket() } answers {
                throwIfDenied(Denial.ReadingBuckets)
                remaining.hasNext()
            }
            every { getNextBucket(any()) } answers {
                remaining.next().copyTo(firstArg())
                true
            }
        }
    }

    private data class Entry(
        val transport: Int = -1,
        val subscriberId: String? = null,
        val uid: Int?,
        val state: Int,
        val upload: Long,
        val download: Long,
        val start: Long,
        val end: Long,
    ) {
        fun overlap(from: Long, until: Long): Long = (minOf(end, until) - maxOf(start, from)).coerceAtLeast(0L)

        // Bucket has no public setters
        fun copyTo(bucket: NetworkStats.Bucket) {
            fun set(name: String, value: Any) =
                NetworkStats.Bucket::class.java.getDeclaredField(name).apply { isAccessible = true }.set(bucket, value)
            set("mUid", uid ?: NetworkStats.Bucket.UID_ALL)
            set("mState", state)
            set("mTxBytes", upload)
            set("mRxBytes", download)
            set("mBeginTimeStamp", start)
            set("mEndTimeStamp", end)
        }
    }

    private companion object {
        const val BUCKET_MS = 2 * 60 * 60 * 1000L
    }
}
