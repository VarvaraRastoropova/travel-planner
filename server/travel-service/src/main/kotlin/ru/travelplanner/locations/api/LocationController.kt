package ru.travelplanner.locations.api

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.locations.application.LocationService
import ru.travelplanner.locations.domain.FoundLocation

@RestController
@RequestMapping("/api/locations")
class LocationController(private val locationService: LocationService) {
    @GetMapping("/point")
    fun describePoint(@RequestParam latitude: Double, @RequestParam longitude: Double): FoundLocation =
        locationService.describePoint(latitude, longitude)

    @GetMapping("/city")
    fun findCity(@RequestParam latitude: Double, @RequestParam longitude: Double): FoundLocation =
        locationService.findCity(latitude, longitude)

    @GetMapping("/cities")
    fun findCities(@RequestParam query: String): List<FoundLocation> = locationService.findCities(query)

    @GetMapping("/places")
    fun findPlaces(
        @RequestParam query: String,
        @RequestParam(required = false) city: String?,
        @RequestParam(required = false) latitude: Double?,
        @RequestParam(required = false) longitude: Double?,
    ): List<FoundLocation> = locationService.findPlaces(query, city, latitude, longitude)

    @PostMapping("/nearby")
    fun findNearby(@RequestBody request: NearbyPlacesRequest): List<FoundLocation> =
        locationService.findNearby(request.latitude, request.longitude, request.radiusMeters, request.tags, request.name)
}
