package ru.travelplanner.generation.domain

import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationSelection
import ru.travelplanner.routes.domain.RoutePoint

object RequiredPlaceResolver {
    fun resolve(query: String, candidates: List<FoundLocation>, start: RoutePoint, maxDistanceMeters: Double): FoundLocation {
        if (candidates.isEmpty()) throw NotFoundException("Error: Required place '$query' was not found. Please clarify its name.")
        val nearby = candidates.filter { RouteHelper.distanceBetween(start, RoutePoint(it.latitude, it.longitude)) <= maxDistanceMeters }
        return LocationSelection.nearest(nearby, start)
            ?: throw NotFoundException("Error: Required place '$query' is outside the requested walking distance.")
    }
}
