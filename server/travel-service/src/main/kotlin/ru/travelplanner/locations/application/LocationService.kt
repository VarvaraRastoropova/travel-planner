package ru.travelplanner.locations.application

import org.springframework.stereotype.Service
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.locations.domain.PlaceSearchRules

@Service
class LocationService(private val locationProvider: LocationProvider) {
    fun describePoint(latitude: Double, longitude: Double): FoundLocation {
        RouteHelper.validateCoordinates(latitude, longitude)
        return locationProvider.describePoint(latitude, longitude)
    }

    fun findCity(latitude: Double, longitude: Double): FoundLocation {
        RouteHelper.validateCoordinates(latitude, longitude)
        return locationProvider.findCity(latitude, longitude)
    }

    fun findCities(query: String): List<FoundLocation> {
        val preparedQuery = prepareQuery(query)
        return locationProvider.findCities(preparedQuery)
    }

    fun findPlaces(query: String, city: String?, latitude: Double?, longitude: Double?): List<FoundLocation> {
        val preparedQuery = prepareQuery(query)
        if (city.isNullOrBlank()) {
            require(latitude != null && longitude != null) { "Error: Specify a city or provide your coordinates." }
            return locationProvider.findPlaces(preparedQuery, findCity(latitude, longitude))
        }

        val cities = findCities(city)
        if (cities.isEmpty()) throw NotFoundException("Error: City not found.")
        require(cities.size == 1) { "Error: Specify a city name that identifies exactly one city." }
        return locationProvider.findPlaces(preparedQuery, cities.single())
    }

    fun findNearby(latitude: Double, longitude: Double, radiusMeters: Int, tags: Map<String, String>, name: String?): List<FoundLocation> {
        RouteHelper.validateCoordinates(latitude, longitude)
        require(radiusMeters in 100..10000) { "Error: Search radius must be between 100 and 10000 meters." }
        PlaceSearchRules.validate(tags, name)
        return locationProvider.findNearby(latitude, longitude, radiusMeters, tags, name)
    }

    private fun prepareQuery(query: String): String {
        val preparedQuery = query.trim()
        require(preparedQuery.length in 1..200) {
            "Error: Search query must contain between 1 and 200 characters."
        }

        return preparedQuery
    }
}
