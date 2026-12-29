package ru.travelplanner.locations.domain

import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.routes.domain.RoutePoint

object LocationSelection {
    fun reference(city: FoundLocation, latitude: Double?, longitude: Double?): RoutePoint {
        val bounds = city.bounds
        if (latitude != null &&
            longitude != null &&
            bounds != null &&
            latitude in bounds.south..bounds.north &&
            longitude in bounds.west..bounds.east
        ) {
            return RoutePoint(latitude, longitude)
        }
        return RoutePoint(city.latitude, city.longitude)
    }

    fun nearest(candidates: List<FoundLocation>, reference: RoutePoint): FoundLocation? =
        candidates.minByOrNull { RouteHelper.distanceBetween(reference, RoutePoint(it.latitude, it.longitude)) }
}
