package ru.travelplanner.locations.api

data class NearbyPlacesRequest(
    val latitude: Double,
    val longitude: Double,
    val tags: Map<String, String>,
    val radiusMeters: Int = 1500,
    val name: String? = null,
)
