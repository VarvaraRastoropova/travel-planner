package ru.travelplanner.generation.domain

import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

object RequiredPlaceResolver {
    private const val DUPLICATE_DISTANCE_METERS = 25.0

    fun resolve(query: String, candidates: List<FoundLocation>, start: RoutePoint, maxDistanceMeters: Double): FoundLocation {
        if (candidates.isEmpty()) throw NotFoundException("Error: Required place '$query' was not found. Please clarify its name.")
        val nearby = candidates.filter { RouteHelper.distanceBetween(start, RoutePoint(it.latitude, it.longitude)) <= maxDistanceMeters }
        if (nearby.isEmpty()) throw NotFoundException("Error: Required place '$query' is outside the requested walking distance.")
        val unique = mutableListOf<FoundLocation>()
        nearby.forEach { candidate ->
            val duplicate = unique.any { place ->
                place.name.equals(candidate.name, ignoreCase = true) &&
                    RouteHelper.distanceBetween(
                        RoutePoint(place.latitude, place.longitude),
                        RoutePoint(candidate.latitude, candidate.longitude),
                    ) <=
                    DUPLICATE_DISTANCE_METERS
            }
            if (!duplicate) unique.add(candidate)
        }
        require(unique.size == 1) { "Error: Required place '$query' is ambiguous. Please specify its full name or address." }
        return unique.single()
    }
}
