package com.leekleak.trafficlight.ui.datausage

import com.leekleak.core.util.DataSize
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatDataUsageSize(bytes: Long, metric: Boolean): String {
    if (bytes <= 0L) return "0 MB"
    return DataSize(bytes).toString(metric = metric)
}

fun formatDataUsageDate(
    date: LocalDate,
    today: LocalDate,
    todayLabel: String,
    locale: Locale = Locale.getDefault(),
): String {
    if (date == today) return todayLabel
    return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
}
