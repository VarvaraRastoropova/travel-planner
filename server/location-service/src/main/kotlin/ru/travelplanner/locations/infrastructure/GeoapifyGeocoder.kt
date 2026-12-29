package ru.travelplanner.locations.infrastructure

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClientException
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.infrastructure.HttpRequests
import ru.travelplanner.infrastructure.createHttpClient
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.domain.LocationQueries
import tools.jackson.databind.JsonNode

@Component
class GeoapifyGeocoder(
    @Value("\${http.connect-timeout-ms}") connectTimeout: Int,
    @Value("\${http.read-timeout-ms}") readTimeout: Int,
    @Value("\${geoapify.base-url}") baseUrl: String,
    @Value("\${geoapify.api-key}") private val apiKey: String,
) {
    private val client = createHttpClient(baseUrl, connectTimeout, readTimeout)

    fun describePoint(latitude: Double, longitude: Double): FoundLocation = requestLocations(
        "/v1/geocode/reverse",
        mapOf("lat" to latitude.toString(), "lon" to longitude.toString(), "limit" to "1"),
    ).firstOrNull() ?: throw NotFoundException("Error: Place was not found for these coordinates.")

    fun findCity(latitude: Double, longitude: Double): FoundLocation {
        val cities = requestLocations(
            "/v1/geocode/reverse",
            mapOf(
                "lat" to latitude.toString(),
                "lon" to longitude.toString(),
                "type" to "city",
            ),
        )

        return cities.firstOrNull() ?: throw NotFoundException("Error: City was not found for these coordinates.")
    }

    fun findCities(query: String): List<FoundLocation> = requestLocations(
        "/v1/geocode/search",
        mapOf(
            "text" to LocationQueries.city(query),
            "type" to "city",
            "bias" to "countrycode:none",
            "limit" to "5",
        ),
    ).distinctBy { location -> location.bounds ?: (location.latitude to location.longitude) }

    fun findPlaces(query: String, city: FoundLocation): List<FoundLocation> {
        val bounds = city.bounds ?: throw ExternalServiceException("Error: City search bounds are missing.")
        return requestLocations(
            "/v1/geocode/search",
            mapOf(
                "text" to "$query, ${city.name}",
                "filter" to "rect:${bounds.west},${bounds.south},${bounds.east},${bounds.north}",
                "bias" to "countrycode:none",
                "limit" to "5",
            ),
            placesOnly = true,
        )
    }

    private fun requestLocations(path: String, parameters: Map<String, String>, placesOnly: Boolean = false): List<FoundLocation> {
        if (apiKey.isBlank()) {
            throw ExternalServiceException("Error: Geoapify API key is not configured.")
        }

        val response = try {
            HttpRequests.execute {
                client.get()
                    .uri { builder ->
                        builder.path(path)
                            .queryParam("format", "json")
                            .queryParam("lang", "ru")
                            .queryParam("apiKey", apiKey)

                        parameters.forEach { (name, value) ->
                            builder.queryParam(name, value)
                        }

                        builder.build()
                    }
                    .retrieve()
                    .body(JsonNode::class.java)
            }
        } catch (_: RestClientException) {
            throw ExternalServiceException("Error: Geoapify request failed.")
        }

        val results = response?.get("results")

        if (results == null || !results.isArray) {
            throw ExternalServiceException("Error: Geoapify returned an invalid response.")
        }

        val locations = results.filter {
            !placesOnly || it.path("result_type").asString("") !in setOf("city", "state", "county", "country", "postcode")
        }.map { it to toLocation(it) }
        return locations.filterIndexed { index, (result, location) ->
            !placesOnly ||
                result.path("result_type").asString() != "street" ||
                locations.take(index).none { (previous, candidate) ->
                    previous.path("result_type").asString() == "street" &&
                        previous.path("city").asString() == result.path("city").asString() &&
                        GeocodingMatches.sameStreet(location, candidate)
                }
        }.map { it.second }
    }

    private fun toLocation(result: JsonNode): FoundLocation {
        val id = result.path("place_id").asString("")
        val address = result.path("formatted").asString("")
        val name = result.path("name").asString("")
            .ifBlank { result.path("address_line1").asString("") }
            .ifBlank { address }

        if (
            id.isBlank() ||
            address.isBlank() ||
            !result.path("lat").isNumber ||
            !result.path("lon").isNumber
        ) {
            throw ExternalServiceException("Error: Geoapify returned invalid location data.")
        }

        val bbox = result.get("bbox")
        val bounds = if (
            bbox != null &&
            listOf("lon1", "lat1", "lon2", "lat2").all { bbox.path(it).isNumber }
        ) {
            LocationBounds(
                west = bbox.path("lon1").asDouble(),
                south = bbox.path("lat1").asDouble(),
                east = bbox.path("lon2").asDouble(),
                north = bbox.path("lat2").asDouble(),
            )
        } else {
            null
        }

        return FoundLocation(
            id = id,
            name = name,
            address = address,
            latitude = result.path("lat").asDouble(),
            longitude = result.path("lon").asDouble(),
            bounds = bounds,
        )
    }
}
