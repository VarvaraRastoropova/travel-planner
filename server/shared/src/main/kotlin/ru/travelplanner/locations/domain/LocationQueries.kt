package ru.travelplanner.locations.domain

object LocationQueries {
    fun city(query: String): String = when (query.trim().lowercase().removeSuffix(".")) {
        "питер", "спб", "st petersburg", "st. petersburg", "saint-petersburg" -> "Санкт-Петербург"
        "мск" -> "Москва"
        else -> query.trim()
    }
}
