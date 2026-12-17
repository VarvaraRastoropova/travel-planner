package ru.travelplanner.routes.domain

data class Preferences(
    val city: String?,
    val locationQuery: String?,
    val durationMinutes: Int,
    val maxDistanceKm: Double,
    val interests: List<String>,
    val requiredPlaces: List<String> = emptyList(),
    val searches: List<PlaceSearch> = emptyList(),
    val walkingOnly: Boolean = false,
    val startingSearch: PlaceSearch? = null,
    val timedWalk: Boolean = false,
    val durationSpecified: Boolean = true,
    val distanceSpecified: Boolean = true,
    val walkArea: String? = null,
    val returnToStart: Boolean = false,
)
