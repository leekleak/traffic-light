package com.leekleak.trafficlight.database

import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.model.DataUID
import java.time.LocalDate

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

data class UsageCell(
    val type: DataType,
    val direction: DataDirection,
    val state: DataState?,
)

data class UsageBreakdown(
    val cells: Map<UsageCell, Long> = emptyMap(),
) {
    val stateKnown: Boolean
        get() = cells.keys.none { it.state == null }

    fun usage(
        type: DataType = DataType.All,
        direction: DataDirection = DataDirection.Bidirectional,
        state: DataState = DataState.All,
    ): Long = cells.entries.sumOf { [cell, bytes] ->
        val matches = (type == DataType.All || cell.type == type) &&
            (direction == DataDirection.Bidirectional || cell.direction == direction) &&
            (state == DataState.All || cell.state == state)
        if (matches) bytes else 0L
    }
}

data class TimespanUsage(
    val totalUsage: AppUsage = AppUsage(allApp, DayUsage()),
    val split1: DirectionSplit = DirectionSplit(),
    val split2: DirectionSplit = DirectionSplit(),
    val appUsages: List<AppUsage> = emptyList(),
)