package ru.travelplanner.locations.infrastructure

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.infrastructure.HttpRequests
import ru.travelplanner.infrastructure.createHttpClient
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.domain.LocationProvider
import tools.jackson.databind.JsonNode

@Component
class GeoapifyLocationProvider(
    @Value("\${http.connect-timeout-ms}") connectTimeout: Int,
    @Value("\${http.read-timeout-ms}") readTimeout: Int,
    @Value("\${geoapify.base-url}") baseUrl: String,
    @Value("\${geoapify.api-key}") private val apiKey: String,
) : LocationProvider {
    private val client = createHttpClient(baseUrl, connectTimeout, readTimeout)

    override fun findCity(latitude: Double, longitude: Double): FoundLocation {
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

    override fun findCities(query: String): List<FoundLocation> = requestLocations(
        "/v1/geocode/search",
        mapOf(
            "text" to query,
            "type" to "city",
            "bias" to "countrycode:none",
            "limit" to "5",
        ),
    )

    override fun findPlaces(query: String, city: FoundLocation): List<FoundLocation> {
        val bounds = city.bounds ?: throw ExternalServiceException("Error: City search bounds are missing.")
        val filter = "rect:${bounds.west},${bounds.south},${bounds.east},${bounds.north}"

        return requestLocations(
            "/v1/geocode/search",
            mapOf(
                "text" to "$query, ${city.name}",
                "filter" to filter,
                "bias" to "countrycode:none",
                "limit" to "5",
            ),
            placesOnly = true,
        )
    }

    override fun findNearby(latitude: Double, longitude: Double, radiusMeters: Int, categories: List<String>): List<FoundLocation> {
        if (apiKey.isBlank()) {
            throw ExternalServiceException("Error: Geoapify API key is not configured.")
        }

        val response = try {
            HttpRequests.execute {
                client.get()
                    .uri { builder ->
                        builder.path("/v2/places")
                            .queryParam("apiKey", apiKey)
                            .queryParam("categories", categories.joinToString(","))
                            .queryParam("filter", "circle:$longitude,$latitude,$radiusMeters")
                            .queryParam("bias", "proximity:$longitude,$latitude")
                            .queryParam("limit", 20)
                            .build()
                    }
                    .retrieve()
                    .body(JsonNode::class.java)
            }
        } catch (_: HttpClientErrorException.BadRequest) {
            throw IllegalArgumentException("Error: Geoapify rejected the place search parameters.")
        } catch (_: RestClientException) {
            throw ExternalServiceException("Error: Geoapify place search failed.")
        }

        val features = response?.get("features")

        if (features == null || !features.isArray) {
            throw ExternalServiceException("Error: Geoapify returned an invalid place search response.")
        }

        return features.asSequence().map { feature ->
            toLocation(feature.path("properties"))
        }.toList()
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

        return results.asSequence().filter { result ->
            !placesOnly ||
                result.path("result_type").asString("") !in setOf("city", "state", "county", "country", "postcode")
        }.map { result -> toLocation(result) }.toList()
    }

    private fun toLocation(result: JsonNode): FoundLocation {
        val id = result.path("place_id").asString("")
        val address = result.path("formatted").asString("")
        val name = result.path("name").asString("")
            .ifBlank { result.path("city").asString("") }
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
