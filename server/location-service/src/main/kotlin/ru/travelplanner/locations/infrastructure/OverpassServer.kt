package ru.travelplanner.locations.infrastructure

import ru.travelplanner.locations.domain.LocationBounds

data class OverpassServer(val url: String, val bounds: LocationBounds? = null) {
    fun covers(latitude: Double, longitude: Double): Boolean =
        bounds == null || latitude in bounds.south..bounds.north && longitude in bounds.west..bounds.east
}
