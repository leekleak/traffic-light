package com.leekleak.trafficlight.model

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import com.leekleak.core.util.fromTimestamp
import com.leekleak.core.util.getName
import com.leekleak.core.util.toTimestamp
import com.leekleak.trafficlight.charts.model.ScrollableBarData
import com.leekleak.trafficlight.database.AppUsage
import com.leekleak.trafficlight.database.DataDirection
import com.leekleak.trafficlight.database.DataDirection.Bidirectional
import com.leekleak.trafficlight.database.DataDirection.Download
import com.leekleak.trafficlight.database.DataDirection.Upload
import com.leekleak.trafficlight.database.DataType
import com.leekleak.trafficlight.database.DayUsage
import com.leekleak.trafficlight.database.DirectionSplit
import com.leekleak.trafficlight.database.HourUsage
import com.leekleak.trafficlight.database.TimespanUsage
import com.leekleak.trafficlight.database.UsageQuery
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.AppManager.Companion.otherUsersApp
import com.leekleak.trafficlight.model.AppManager.Companion.specialUIDs
import com.leekleak.trafficlight.model.AppManager.Companion.unknownApp
import com.leekleak.trafficlight.ui.history.DateParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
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
    ): Long {
        val startStamp = startDate.toTimestamp()
        val endStamp = endDate.toTimestamp()
        return getNetworkDataForType(startStamp, endStamp, subscriberId, query.dataType).sumOf { usage ->
            val uid = usage.uid
            when {
                uid != null && uid in excludedApps -> 0L
                uid == query.dataUID.uid || query.dataUID.uidQuery == null ->
                    usage.forDirection(query.dataDirection)
                else -> 0L
            }
        }
    }

    suspend fun getNetworkDataForType(
        startStamp: Long,
        endStamp: Long,
        subscriberId: String?,
        type: DataType
    ): List<UsageData> = withContext(Dispatchers.IO) {
        val queryIndex = type.queryIndex ?: return@withContext listOf()

        val bucketsDeferred = async {
            val result = mutableListOf<UsageData>()
            networkStatsManager.querySummary(queryIndex, subscriberId, startStamp, endStamp).use { summary ->
                val map = mutableMapOf<Int, UsageData>()
                while (summary.hasNextBucket()) {
                    val bucket = NetworkStats.Bucket()
                    summary.getNextBucket(bucket)
                    map.merge(bucket.uid, UsageData(bucket.txBytes, bucket.rxBytes, bucket.uid)) { old, new ->
                        old.copy(upload = old.upload + new.upload, download = old.download + new.download)
                    }
                }
                result.addAll(map.values)
            }
            result
        }

        val deviceTotalDeferred = async {
            try {
                networkStatsManager.querySummaryForDevice(queryIndex, subscriberId, startStamp, endStamp)
            } catch (e: SecurityException) {
                Timber.e(e)
                null
            }
        }

        val buckets = bucketsDeferred.await().toMutableList()
        val deviceTotal = deviceTotalDeferred.await() ?: return@withContext emptyList()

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
    ): List<UsageData> = withContext(Dispatchers.IO) {
        val typeQuery = type.queryIndex ?: return@withContext listOf()
        val map = mutableMapOf<LocalDateTime, UsageData>()
        if (uid != null) {
            val summary = networkStatsManager.queryDetailsForUid(typeQuery, subscriberId, startStamp, endStamp, uid)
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
            summary.close()
        } else {
            val hours2 = 1000 * 60 * 60 * 2L
            coroutineScope {
                (startStamp..<endStamp step hours2).map { i ->
                    async(Dispatchers.IO) {
                        val bucket = networkStatsManager.querySummaryForDevice(typeQuery, subscriberId, i, i + hours2)
                        val end = fromTimestamp(bucket.endTimeStamp)
                        val start = fromTimestamp(bucket.startTimeStamp)
                        UsageData(bucket.txBytes, bucket.rxBytes, start = start, end = end)
                    }
                }.awaitAll()
            }.forEach { usage ->
                map.merge(usage.start, usage) { old, new ->
                    old.copy(
                        upload = old.upload + new.upload,
                        download = old.download + new.download
                    )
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
    ): TimespanUsage {
        val usage1 = getNetworkDataForType(startStamp, endStamp, subscriberId, query1.dataType)
        val usage2 = getNetworkDataForType(startStamp, endStamp, subscriberId, query2.dataType)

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

        val totalUsage = DayUsage(
            usage1 = allRows.sumOf { it.usage.usage1 },
            usage2 = allRows.sumOf { it.usage.usage2 }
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
                upload = usage1.sumOf { it.upload },
                download = usage1.sumOf { it.download },
            ),
            split2 = DirectionSplit(
                upload = usage2.sumOf { it.upload },
                download = usage2.sumOf { it.download },
            ),
        )
    }

    suspend fun getAllHourUsage(
        dateParams: DateParams,
        query1: UsageQuery,
        query2: UsageQuery
    ): List<HourUsage> {
        val [startDate, endDate] = dateParams.getStartEndDates()
        val startTime = startDate.atStartOfDay().toTimestamp()
        val endTime = endDate.atStartOfDay().toTimestamp()

        val usage1 = getNetworkDataForTypeHourly(startTime, endTime, null, query1.dataType, query1.dataUID.uidQuery)
        val usage2 = getNetworkDataForTypeHourly(startTime, endTime, null, query2.dataType, query2.dataUID.uidQuery)
        val map1 = mutableMapOf<Int, UsageData>()
        val map2 = mutableMapOf<Int, UsageData>()

        for ([usageList, query, map] in listOf(
            Triple(usage1, query1, map1),
            Triple(usage2, query2, map2),
        )) {
            usageList.forEach { usage ->
                map.merge(usage.start.hour, usage) { old, new ->
                    old.copy(
                        upload = old.upload + new.upload,
                        download = old.download + new.download,
                        start = minOf(old.start, new.start),
                        end = maxOf(old.end, new.end)
                    )
                }
            }
        }

        return (map1.keys + map2.keys).sorted().map { hour ->
            val data1 = map1[hour]
            val data2 = map2[hour]
            HourUsage(
                start = listOfNotNull(data1, data2).minOf { it.start },
                end = listOfNotNull(data1, data2).maxOf { it.end },
                usage = DayUsage(
                    date = dateParams.day,
                    usage1 = data1?.forDirection(query1.dataDirection) ?: 0L,
                    usage2 = data2?.forDirection(query2.dataDirection) ?: 0L
                ),
            )
        }
    }

    fun daysUsage(
        startDate: LocalDate,
        endDate: LocalDate,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery? = null
    ): Flow<List<ScrollableBarData>> = flow {
        val range = startDate.toEpochDay() until endDate.toEpochDay()
        val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val days = range.map { epochDay ->
            val day = LocalDate.ofEpochDay(epochDay)
            day to day.plusDays(1)
        }

        val data = days.mapIndexed { i, day ->
            val dayStart = day.first
            ScrollableBarData(
                label = dayStart.dayOfMonth.toString(),
                highlight = dayStart.dayOfWeek == firstDayOfWeek,
                monthLabel = if (dayStart.dayOfMonth == 1 || i == 0) {
                    dayStart.month.getName(TextStyle.FULL_STANDALONE)
                } else {
                    null
                },
            )
        }.toMutableList()

        fillPeriodUsage(data, days, usageQuery1, usageQuery2)
        emit(data.toList())
    }

    fun weeksUsage(
        startDate: LocalDate,
        endDate: LocalDate,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery? = null
    ): Flow<List<ScrollableBarData>> = flow {
        val weekFields = WeekFields.of(Locale.getDefault())
        val firstDayOfWeek = weekFields.firstDayOfWeek
        val weeks = mutableListOf<Pair<LocalDate, LocalDate>>()
        var start = startDate.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        while (start < endDate) {
            weeks.add(start to start.plusDays(7))
            start = start.plusWeeks(1)
        }

        val data = weeks.mapIndexed { i, week ->
            val weekStart = week.first
            ScrollableBarData(
                label = weekStart[weekFields.weekOfWeekBasedYear()].toString(),
                monthLabel = if (i == 0 || weekStart.month != weeks[i - 1].first.month) {
                    weekStart.month.getName(TextStyle.FULL_STANDALONE)
                } else {
                    null
                },
            )
        }.toMutableList()

        fillPeriodUsage(data, weeks, usageQuery1, usageQuery2)
        emit(data.toList())
    }

    fun monthsUsage(
        startDate: LocalDate,
        endDate: LocalDate,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery? = null
    ): Flow<List<ScrollableBarData>> = flow {
        val months = mutableListOf<Pair<LocalDate, LocalDate>>()
        var start = startDate.withDayOfMonth(1)
        while (start < endDate) {
            months.add(start to start.plusMonths(1))
            start = start.plusMonths(1)
        }

        val data = months.mapIndexed { i, month ->
            val monthStart = month.first
            ScrollableBarData(
                label = monthStart.month.getName(TextStyle.FULL_STANDALONE),
                monthLabel = if (i == 0 || monthStart.year != months[i - 1].first.year) {
                    monthStart.year.toString()
                } else {
                    null
                },
            )
        }.toMutableList()

        fillPeriodUsage(data, months, usageQuery1, usageQuery2)
        emit(data.toList())
    }

    private suspend fun fillPeriodUsage(
        data: MutableList<ScrollableBarData>,
        periods: List<Pair<LocalDate, LocalDate>>,
        usageQuery1: UsageQuery?,
        usageQuery2: UsageQuery?,
    ) {
        coroutineScope {
            data.indices.map { i ->
                async(Dispatchers.IO) {
                    val [start, end] = periods[i]
                    val usages = listOf(
                        async { usageQuery1?.let { totalDayUsage(it, start, endDate = end) } },
                        async { usageQuery2?.let { totalDayUsage(it, start, endDate = end) } }
                    ).awaitAll()
                    data[i] = data[i].copy(
                        y1 = usages[0] ?: 0L,
                        y2 = usages[1] ?: 0L,
                    )
                }
            }.awaitAll()
        }
    }

    suspend fun queryDetails(queryIndex: Int, subscriberId: String?, startStamp: Long, endStamp: Long): NetworkStats = withContext(Dispatchers.IO) {
        networkStatsManager.queryDetails(queryIndex, subscriberId, startStamp, endStamp)
    }
}