package ru.travelplanner.generation.application

import org.springframework.stereotype.Component
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.routes.domain.RoutePoint
import kotlin.math.cos

@Component
class AreaWalk(private val locations: LocationProvider) {
    fun points(area: String?, city: FoundLocation, parkQuery: String?, namedPlaces: List<FoundLocation>, radius: Int): List<RoutePoint> =
        when (area) {
            "center" -> centerWalk(city, radius)
            "park" -> parkWalk(city, parkQuery, namedPlaces, radius)
            else -> emptyList()
        }

    private fun centerWalk(city: FoundLocation, radius: Int): List<RoutePoint> {
        val center = RoutePoint(city.latitude, city.longitude, city.name, city.address)
        val sights = locations.findNearby(city.latitude, city.longitude, radius.coerceAtMost(1500), mapOf("tourism" to "attraction"), null)
            .map { RoutePoint(it.latitude, it.longitude, it.name, it.address) }
        val first = sights.minByOrNull { kotlin.math.abs(RouteHelper.distanceBetween(center, it) - 450) }
        val next = first?.let { point ->
            sights.filter { RouteHelper.distanceBetween(point, it) >= 180 }
                .minByOrNull { kotlin.math.abs(RouteHelper.distanceBetween(point, it) - 550) }
        }
        if (first == null || next == null) throw NotFoundException("Error: No walking stops were found in the city center.")
        return listOf(center, first, next)
    }

    private fun parkWalk(city: FoundLocation, query: String?, namedPlaces: List<FoundLocation>, radius: Int): List<RoutePoint> {
        val parks = if (query.isNullOrBlank()) {
            locations.findNearby(city.latitude, city.longitude, radius, mapOf("leisure" to "park"), null)
        } else {
            namedPlaces
        }
        for (park in parks.take(4)) {
            val bounds = park.bounds ?: locations.findPlaces(park.name, city).firstOrNull {
                it.name.equals(park.name, ignoreCase = true) && it.bounds != null
            }?.bounds
            if (bounds != null && isWalkableSize(bounds)) return loop(park, bounds)
        }
        throw NotFoundException("Error: A park with known boundaries was not found. Specify the park name.")
    }

    private fun isWalkableSize(bounds: LocationBounds): Boolean {
        val southwest = RoutePoint(bounds.south, bounds.west)
        val northwest = RoutePoint(bounds.north, bounds.west)
        val southeast = RoutePoint(bounds.south, bounds.east)
        return RouteHelper.distanceBetween(southwest, northwest) >= 60 &&
            RouteHelper.distanceBetween(southwest, southeast) >= 60
    }

    private fun loop(park: FoundLocation, bounds: LocationBounds): List<RoutePoint> {
        val latitude = (bounds.south + bounds.north) / 2
        val longitude = (bounds.west + bounds.east) / 2
        val latitudeOffset = ((bounds.north - bounds.south) * 0.24).coerceAtMost(0.004)
        val longitudeOffset = ((bounds.east - bounds.west) * 0.24)
            .coerceAtMost(0.004 / cos(Math.toRadians(latitude)).coerceAtLeast(0.1))
        val start = RoutePoint(latitude - latitudeOffset, longitude - longitudeOffset, park.name, park.address)
        return listOf(
            start,
            RoutePoint(latitude + latitudeOffset, longitude - longitudeOffset),
            RoutePoint(latitude + latitudeOffset, longitude + longitudeOffset),
            RoutePoint(latitude - latitudeOffset, longitude + longitudeOffset),
            start,
        )
    }
}
