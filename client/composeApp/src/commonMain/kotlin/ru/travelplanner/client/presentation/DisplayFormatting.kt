package ru.travelplanner.client.presentation

import kotlin.math.roundToInt

fun formatDate(value: String): String {
    val parts = value.take(10).split("-")
    if (parts.size != 3) return "Дата не указана"
    return "${parts[2]}.${parts[1]}.${parts[0]}"
}

fun formatWalkingDuration(seconds: Double): String {
    val totalMinutes = (seconds / 60).roundToInt().coerceAtLeast(1)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "$minutes мин"
        minutes == 0 -> "$hours ч"
        else -> "$hours ч $minutes мин"
    }
}
