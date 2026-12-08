package com.leekleak.trafficlight.database

import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.DataUID
import java.time.LocalDate
import java.time.LocalDateTime

data class DayUsage(
    val date: LocalDate = LocalDate.now(),
    val usage1: Long = 0L,
    val usage2: Long = 0L
) {
    val totalUsage: Long
        get() = usage1 + usage2
}

data class AppUsage(
    val app: DataUID,
    val usage: DayUsage,
)

data class DirectionSplit(
    val upload: Long = 0L,
    val download: Long = 0L,
)

data class TimespanUsage(
    val totalUsage: AppUsage = AppUsage(allApp, DayUsage()),
    val split1: DirectionSplit = DirectionSplit(),
    val split2: DirectionSplit = DirectionSplit(),
    val appUsages: List<AppUsage> = emptyList(),
)

data class HourUsage(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val usage: DayUsage,
)