package ru.travelplanner.helpers

import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.routes.domain.RoutePoint
import tools.jackson.databind.JsonNode
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object RouteHelper {
    private const val EARTH_RADIUS_METERS = 6371000.0

    fun distanceBetween(first: RoutePoint, second: RoutePoint): Double {
        val latitude = Math.toRadians(second.latitude - first.latitude)
        val longitude = Math.toRadians(second.longitude - first.longitude)
        val value = (
            sin(latitude / 2).pow(2) +
                cos(Math.toRadians(first.latitude)) * cos(Math.toRadians(second.latitude)) * sin(longitude / 2).pow(2)
            ).coerceIn(0.0, 1.0)
        return EARTH_RADIUS_METERS * 2 * atan2(sqrt(value), sqrt(1 - value))
    }

    fun validateCoordinates(latitude: Double, longitude: Double) {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Error: Latitude must be between -90 and 90."
        }

        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Error: Longitude must be between -180 and 180."
        }
    }

    fun toRoutePoint(coordinate: JsonNode): RoutePoint {
        if (
            !coordinate.isArray ||
            coordinate.size() < 2 ||
            !coordinate.path(0).isNumber ||
            !coordinate.path(1).isNumber
        ) {
            throw ExternalServiceException("Error: Geoapify returned invalid route coordinates.")
        }

        val longitude = coordinate.path(0).asDouble()
        val latitude = coordinate.path(1).asDouble()

        try {
            validateCoordinates(latitude, longitude)
        } catch (_: IllegalArgumentException) {
            throw ExternalServiceException("Error: Geoapify returned invalid route coordinates.")
        }

        return RoutePoint(latitude = latitude, longitude = longitude)
    }
}
