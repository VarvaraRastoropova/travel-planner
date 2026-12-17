package ru.travelplanner.locations.infrastructure

import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

object GeocodingMatches {
    private const val MAX_STREET_GAP_METERS = 75.0
    private const val MAX_SEGMENT_DISTANCE_METERS = 1000.0

    fun sameStreet(first: FoundLocation, second: FoundLocation): Boolean {
        if (!first.name.equals(second.name, ignoreCase = true)) return false
        val firstBounds = first.bounds ?: return false
        val secondBounds = second.bounds ?: return false
        val distance = RouteHelper.distanceBetween(
            RoutePoint(first.latitude, first.longitude),
            RoutePoint(second.latitude, second.longitude),
        )
        if (distance > MAX_SEGMENT_DISTANCE_METERS) return false
        val firstEdge = RoutePoint(
            second.latitude.coerceIn(firstBounds.south, firstBounds.north),
            second.longitude.coerceIn(firstBounds.west, firstBounds.east),
        )
        val secondEdge = RoutePoint(
            firstEdge.latitude.coerceIn(secondBounds.south, secondBounds.north),
            firstEdge.longitude.coerceIn(secondBounds.west, secondBounds.east),
        )
        return RouteHelper.distanceBetween(firstEdge, secondEdge) <= MAX_STREET_GAP_METERS
    }
}
