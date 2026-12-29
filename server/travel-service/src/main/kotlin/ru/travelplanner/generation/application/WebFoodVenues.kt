package ru.travelplanner.generation.application

import org.springframework.stereotype.Component
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.recommendations.infrastructure.GrpcPreferenceParser
import ru.travelplanner.routes.domain.RoutePoint

@Component
class WebFoodVenues(private val recommendations: GrpcPreferenceParser, private val locations: LocationProvider) {
    fun find(city: FoundLocation, dish: String, start: RoutePoint, radius: Int): List<FoundLocation> {
        val venues = try {
            recommendations.findFoodVenues(city.name, dish)
        } catch (_: ExternalServiceException) {
            return emptyList()
        }
        return venues.mapNotNull { venue ->
            val candidates = try {
                locations.findPlaces(venue.address, city)
            } catch (_: ExternalServiceException) {
                return@mapNotNull null
            }
            candidates.filter { candidate ->
                matchesStreetAddress(candidate.address, venue.address) &&
                    RouteHelper.distanceBetween(start, RoutePoint(candidate.latitude, candidate.longitude)) <= radius
            }.distinctBy { it.latitude to it.longitude }.singleOrNull()?.copy(name = venue.name, address = "${city.name}, ${venue.address}")
        }.distinctBy { it.id }
    }

    private fun matchesStreetAddress(result: String, requested: String): Boolean {
        val address = streetWords(requested)
        return address.isNotBlank() && " ${streetWords(result)} ".contains(" $address ")
    }

    private fun streetWords(address: String): String = address.lowercase().replace('ё', 'е')
        .replace(Regex("\\bпр[. -]?(?:т|осп\\.?)\\s"), "проспект ")
        .replace(Regex("[^\\p{L}\\p{N}/]+"), " ")
        .split(' ').filter { it.isNotBlank() && it !in ignoredWords }.joinToString(" ")

    private companion object {
        val ignoredWords = setOf("ул", "улица", "дом", "д")
    }
}
