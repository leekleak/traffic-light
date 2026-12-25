package com.leekleak.trafficlight.model

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.text.format.DateFormat
import com.leekleak.core.util.fromTimestamp
import com.leekleak.core.util.getName
import com.leekleak.core.util.toHourString
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.charts.model.BarValue
import com.leekleak.trafficlight.charts.model.ScrollableBarMeta
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataDirection.Bidirectional
import com.leekleak.trafficlight.database.DataDirection.Download
import com.leekleak.trafficlight.database.DataDirection.Upload
import com.leekleak.trafficlight.database.DataState
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DayUsage
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.TimespanUsage
import com.leekleak.trafficlight.database.UsageBreakdown
import com.leekleak.trafficlight.database.UsageCell
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.AppManager.Companion.specialUIDs
import com.leekleak.trafficlight.model.AppManager.Companion.unknownApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

data class UsageData(
    val upload: Long = 0,
    val download: Long = 0,
    val uid: Int? = null,
    val start: LocalDateTime = LocalDateTime.now(),
    val end: LocalDateTime = LocalDateTime.now()
) {
    val total: Long
        get() = upload + download

    fun forDirection(dataDirection: DataDirection): Long = when(dataDirection) {
        Upload -> upload
        Download -> download
        Bidirectional -> upload + download
    }
}

data class UsagePeriod(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val meta: ScrollableBarMeta,
)

fun List<UsagePeriod>.indexContaining(time: LocalDateTime): Int =
    indexOfLast { it.start <= time }.coerceAtLeast(0)

private val NetworkStats.Bucket.dataState: DataState
    get() = if (state == NetworkStats.Bucket.STATE_FOREGROUND) DataState.Foreground else DataState.Background

class NetworkUsageManager(
    private var networkStatsManager: NetworkStatsManager,
    private val appManager: AppManager,
) {
    suspend fun totalDayUsage(
        query: UsageQuery,
        startDate: LocalDate,
        subscriberId: String? = null,
        endDate: LocalDate = startDate.plusDays(1),
        excludedApps: Set<Int> = emptySet(),
    ): Long? = totalUsage(query, startDate.toTimestamp(), endDate.toTimestamp(), subscriberId, excludedApps)

    suspend fun totalUsage(
        query: UsageQuery,
        startStamp: Long,
        endStamp: Long,
        subscriberId: String? = null,
        excludedApps: Set<Int> = emptySet(),
    ): Long? {
        return getNetworkDataForType(startStamp, endStamp, subscriberId, query.dataType, query.dataState)?.sumOf { usage ->
            val uid = usage.uid
            when {
                uid != null && uid in excludedApps -> 0L
                query.matches(usage) -> usage.forDirection(query.dataDirection)
                else -> 0L
            }
        }
    }

    private fun UsageQuery.matches(usage: UsageData): Boolean =
        dataUID.uidQuery == null || usage.uid == dataUID.uid

    private inline fun <T> nullIfDenied(query: () -> T): T? = try {
        query()
    } catch (e: SecurityException) {
        Timber.e(e, "Usage access denied")
        null
    }

    suspend fun getNetworkDataForType(
        startStamp: Long,
        endStamp: Long,
        subscriberId: String?,
        type: DataType,
        state: DataState = DataState.All,
    ): List<UsageData>? = coroutineScope {
        type.queryIndices
            .map { async { getNetworkDataForIndex(startStamp, endStamp, subscriberId, it, state) } }
            .awaitAll()
            .flatMap { it ?: return@coroutineScope null }
            .groupingBy { it.uid }
            .reduce { _, total, usage ->
                total.copy(
                    upload = total.upload + usage.upload,
                    download = total.download + usage.download
                )
            }
            .values.toList()
    }

    private suspend fun getNetworkDataForIndex(
        startStamp: Long,
        endStamp: Long,
        subscriberId: String?,
        queryIndex: Int,
        state: DataState,
    ): List<UsageData>? = withContext(Dispatchers.IO) {
        val bucketsDeferred = async {
            nullIfDenied {
                networkStatsManager.querySummary(queryIndex, subscriberId, startStamp, endStamp).use { summary ->
                    val map = mutableMapOf<Int, UsageData>()
                    while (summary.hasNextBucket()) {
                        val bucket = NetworkStats.Bucket()
                        summary.getNextBucket(bucket)
                        if (state != DataState.All && bucket.dataState != state) continue
                        map.merge(bucket.uid, UsageData(bucket.txBytes, bucket.rxBytes, bucket.uid)) { old, new ->
                            old.copy(upload = old.upload + new.upload, download = old.download + new.download)
                        }
                    }
                    map.values.toList()
                }
            }
        }

        // The device total carries no foreground/background split, so there is nothing to reconcile against
        if (state != DataState.All) return@withContext bucketsDeferred.await()

        val deviceTotalDeferred = async {
            nullIfDenied {
                networkStatsManager.querySummaryForDevice(queryIndex, subscriberId, startStamp, endStamp)
            }
        }

        val buckets = bucketsDeferred.await()?.toMutableList() ?: return@withContext null
        val deviceTotal = deviceTotalDeferred.await() ?: return@withContext null

        // Reconcile with device total to include other users/Secure Folder
        val diffUpload = maxOf(0L, deviceTotal.txBytes - buckets.sumOf { it.upload })
        val diffDownload = maxOf(0L, deviceTotal.rxBytes - buckets.sumOf { it.download })

        if (diffUpload > 0 || diffDownload > 0) {
            val otherUsersUsage = buckets.find { it.uid == otherUsersApp.uid }
            if (otherUsersUsage != null) {
                val index = buckets.indexOf(otherUsersUsage)
                buckets[index] = otherUsersUsage.copy(
                    upload = otherUsersUsage.upload + diffUpload,
                    download = otherUsersUsage.download + diffDownload
                )
            } else {
                buckets.add(UsageData(diffUpload, diffDownload, otherUsersApp.uid))
            }
        }
        buckets
    }

    suspend fun getNetworkDataForTypeHourly(
        startStamp: Long,
        endStamp: Long,
        subscriberId: String?,
        type: DataType,
        uid: Int?
    ): List<UsageData>? = withContext(Dispatchers.IO) {
        val map = mutableMapOf<LocalDateTime, UsageData>()
        for (typeQuery in type.queryIndices) {
            if (uid != null) {
                nullIfDenied {
                    networkStatsManager.queryDetailsForUid(typeQuery, subscriberId, startStamp, endStamp, uid).use { summary ->
                        while (summary.hasNextBucket()) {
                            val bucket = NetworkStats.Bucket()
                            summary.getNextBucket(bucket)
                            val end = fromTimestamp(bucket.endTimeStamp)
                            val start = fromTimestamp(bucket.startTimeStamp)

                            map.merge(start, UsageData(bucket.txBytes, bucket.rxBytes, start = start, end = end))
                            { old, new ->
                                old.copy(
                                    upload = old.upload + new.upload,
                                    download = old.download + new.download
                                )
                            }
                        }
                    }
                } ?: return@withContext null
            } else {
                val hours2 = 1000 * 60 * 60 * 2L
                val usages = nullIfDenied {
                    coroutineScope {
                        (startStamp..<endStamp step hours2).map { i ->
                            async(Dispatchers.IO) {
                                val bucket = networkStatsManager.querySummaryForDevice(typeQuery, subscriberId, i, i + hours2)
                                val end = fromTimestamp(bucket.endTimeStamp)
                                val start = fromTimestamp(bucket.startTimeStamp)
                                UsageData(bucket.txBytes, bucket.rxBytes, start = start, end = end)
                            }
                        }.awaitAll()
                    }
                } ?: return@withContext null
                usages.forEach { usage ->
                    map.merge(usage.start, usage) { old, new ->
                        old.copy(
                            upload = old.upload + new.upload,
                            download = old.download + new.download
                        )
                    }
                }
            }
        }
        return@withContext map.values.toList()
    }

    suspend fun getAllAppUsage(
        startStamp: Long,
        endStamp: Long,
        query1: UsageQuery,
        query2: UsageQuery,
        subscriberId: String? = null
    ): TimespanUsage? {
        val usage1 = getNetworkDataForType(startStamp, endStamp, subscriberId, query1.dataType, query1.dataState) ?: return null
        val usage2 = getNetworkDataForType(startStamp, endStamp, subscriberId, query2.dataType, query2.dataState) ?: return null

        val uids = usage1.map { it.uid }.union(usage2.map { it.uid }).union(specialUIDs).filterNotNull()

        val allRows = uids.map { uid ->
            val uid1 = usage1.find { it.uid == uid } ?: UsageData()
            val uid2 = usage2.find { it.uid == uid } ?: UsageData()
            AppUsage(
                app = appManager.getAppForUID(uid),
                usage = DayUsage(
                    usage1 = uid1.forDirection(query1.dataDirection),
                    usage2 = uid2.forDirection(query2.dataDirection)
                ),
            )
        }

        val matching1 = usage1.filter { query1.matches(it) }
        val matching2 = usage2.filter { query2.matches(it) }

        val totalUsage = DayUsage(
            usage1 = matching1.sumOf { it.forDirection(query1.dataDirection) },
            usage2 = matching2.sumOf { it.forDirection(query2.dataDirection) }
        )

        val apps = allRows
            .filter { it.usage.totalUsage > 0L }
            .sortedWith(
                compareBy<AppUsage> { it.app == unknownApp }
                    .thenByDescending { it.usage.totalUsage }
            )

        return TimespanUsage(
            totalUsage = AppUsage(allApp, totalUsage),
            appUsages = apps,
            split1 = DirectionSplit(
                upload = matching1.sumOf { it.upload },
                download = matching1.sumOf { it.download },
            ),
            split2 = DirectionSplit(
                upload = matching2.sumOf { it.upload },
                download = matching2.sumOf { it.download },
            ),
        )
    }

    suspend fun getAppUsageBreakdown(
        uid: Int,
        startStamp: Long,
        endStamp: Long,
        subscriberId: String? = null,
    ): UsageBreakdown? = coroutineScope {
        val cells = listOf(DataType.Mobile, DataType.Wifi).map { type ->
            async {
                if (uid == otherUsersApp.uid) {
                    // Derived from the device total, which carries no foreground/background split
                    val usages = getNetworkDataForType(startStamp, endStamp, subscriberId, type) ?: return@async null
                    val usage = usages.find { it.uid == uid } ?: UsageData()
                    mapOf(
                        UsageCell(type, Upload, null) to usage.upload,
                        UsageCell(type, Download, null) to usage.download,
                    )
                } else {
                    getStateUsageForUid(uid, startStamp, endStamp, subscriberId, type)
                }
            }
        }.awaitAll()
        UsageBreakdown(buildMap { cells.forEach { putAll(it ?: return@coroutineScope null) } })
    }

    private suspend fun getStateUsageForUid(
        uid: Int,
        startStamp: Long,
        endStamp: Long,
        subscriberId: String?,
        type: DataType,
    ): Map<UsageCell, Long>? = withContext(Dispatchers.IO) {
        val cells = listOf(DataState.Foreground, DataState.Background).flatMap { state ->
            listOf(UsageCell(type, Upload, state), UsageCell(type, Download, state))
        }.associateWithTo(mutableMapOf()) { 0L }

        nullIfDenied {
            networkStatsManager.querySummary(type.queryIndices.single(), subscriberId, startStamp, endStamp).use { summary ->
                val bucket = NetworkStats.Bucket()
                while (summary.hasNextBucket()) {
                    summary.getNextBucket(bucket)
                    if (bucket.uid != uid) continue
                    val state = bucket.dataState
                    cells.merge(UsageCell(type, Upload, state), bucket.txBytes) { old, new -> old + new }
                    cells.merge(UsageCell(type, Download, state), bucket.rxBytes) { old, new -> old + new }
                }
            }
            cells
        }
    }

    suspend fun daysUsage(
        startDate: LocalDate,
        endDate: LocalDate,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery? = null
    ): List<BarValue>? = coroutineScope {
        dayPeriods(startDate, endDate)
            .map { async { periodUsage(it, usageQuery1, usageQuery2) } }
            .awaitAll()
            .map { it ?: return@coroutineScope null }
    }

    fun dayPeriods(startDate: LocalDate, endDate: LocalDate): List<UsagePeriod> {
        val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        return (startDate.toEpochDay() until endDate.toEpochDay()).mapIndexed { i, epochDay ->
            val day = LocalDate.ofEpochDay(epochDay)
            UsagePeriod(
                start = day.atStartOfDay(),
                end = day.plusDays(1).atStartOfDay(),
                meta = ScrollableBarMeta(
                    label = day.dayOfMonth.toString(),
                    highlight = day.dayOfWeek == firstDayOfWeek,
                    monthLabel = if (day.dayOfMonth == 1 || i == 0) {
                        day.month.getName(TextStyle.FULL_STANDALONE)
                    } else {
                        null
                    },
                ),
            )
        }
    }

    fun hourPeriods(
        startDate: LocalDate,
        endDate: LocalDate,
        until: LocalDateTime,
    ): List<UsagePeriod> {
        val locale = Locale.getDefault()
        val dayFormatter = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
        return (startDate.toEpochDay() until endDate.toEpochDay())
            .flatMap { epochDay ->
                val day = LocalDate.ofEpochDay(epochDay)
                (0 until 24 step 2).map { hour -> day.atTime(hour, 0) }
            }
            .filter { it <= until }
            .mapIndexed { i, start ->
                UsagePeriod(
                    start = start,
                    end = start.plusHours(2),
                    meta = ScrollableBarMeta(
                        label = start.toLocalTime().toHourString(),
                        highlight = start.hour == 0,
                        monthLabel = if (start.hour == 0 || i == 0) {
                            start.format(dayFormatter)
                        } else {
                            null
                        },
                    ),
                )
            }
    }

    fun weekPeriods(startDate: LocalDate, endDate: LocalDate): List<UsagePeriod> {
        val weekFields = WeekFields.of(Locale.getDefault())
        val weekStarts = mutableListOf<LocalDate>()
        var start = startDate.with(TemporalAdjusters.previousOrSame(weekFields.firstDayOfWeek))
        while (start < endDate) {
            weekStarts.add(start)
            start = start.plusWeeks(1)
        }

        return weekStarts.mapIndexed { i, weekStart ->
            UsagePeriod(
                start = weekStart.atStartOfDay(),
                end = weekStart.plusDays(7).atStartOfDay(),
                meta = ScrollableBarMeta(
                    label = weekStart[weekFields.weekOfWeekBasedYear()].toString(),
                    monthLabel = if (i == 0 || weekStart.month != weekStarts[i - 1].month) {
                        weekStart.month.getName(TextStyle.FULL_STANDALONE)
                    } else {
                        null
                    },
                ),
            )
        }
    }

    fun monthPeriods(startDate: LocalDate, endDate: LocalDate): List<UsagePeriod> {
        val monthStarts = mutableListOf<LocalDate>()
        var start = startDate.withDayOfMonth(1)
        while (start < endDate) {
            monthStarts.add(start)
            start = start.plusMonths(1)
        }

        return monthStarts.mapIndexed { i, monthStart ->
            UsagePeriod(
                start = monthStart.atStartOfDay(),
                end = monthStart.plusMonths(1).atStartOfDay(),
                meta = ScrollableBarMeta(
                    label = monthStart.month.getName(TextStyle.FULL_STANDALONE),
                    monthLabel = if (i == 0 || monthStart.year != monthStarts[i - 1].year) {
                        monthStart.year.toString()
                    } else {
                        null
                    },
                ),
            )
        }
    }

    suspend fun periodUsage(
        period: UsagePeriod,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery?,
    ): BarValue? = coroutineScope {
        val startStamp = period.start.toTimestamp()
        val endStamp = period.end.toTimestamp()
        val usage1 = async(Dispatchers.IO) {
            if (usageQuery1 != null) totalUsage(usageQuery1, startStamp, endStamp) else 0L
        }
        val usage2 = async(Dispatchers.IO) {
            if (usageQuery2 != null) totalUsage(usageQuery2, startStamp, endStamp) else 0L
        }
        BarValue(
            y1 = usage1.await() ?: return@coroutineScope null,
            y2 = usage2.await() ?: return@coroutineScope null,
        )
    }

    suspend fun lastFinishedBucketEnd(
        queryIndex: Int,
        subscriberId: String?,
        startStamp: Long,
        now: Long,
    ): Long? = withContext(Dispatchers.IO) {
        nullIfDenied {
            // Reading the buckets makes further system calls, so it can be denied as well
            networkStatsManager.queryDetails(queryIndex, subscriberId, startStamp, now).use { details ->
                var lastEnd = startStamp
                val bucket = NetworkStats.Bucket()
                while (details.hasNextBucket()) {
                    details.getNextBucket(bucket)
                    if (bucket.endTimeStamp > now) {
                        lastEnd = maxOf(lastEnd, bucket.startTimeStamp)
                        break
                    }
                    lastEnd = maxOf(lastEnd, bucket.endTimeStamp)
                }
                lastEnd
            }
        }
    }
}