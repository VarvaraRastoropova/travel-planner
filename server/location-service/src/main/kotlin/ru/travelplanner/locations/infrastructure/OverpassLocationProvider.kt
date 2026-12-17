package ru.travelplanner.locations.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.infrastructure.createHttpClient
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.domain.LocationProvider
import ru.travelplanner.locations.domain.PlaceSearchRules
import ru.travelplanner.routes.domain.RoutePoint
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.Semaphore

@Component
class OverpassLocationProvider(
    private val geocoder: GeoapifyGeocoder,
    private val geoapifyPlaces: GeoapifyPlaces,
    private val mapper: JsonMapper,
    private val cache: OverpassCache,
    properties: OverpassProperties,
) : LocationProvider {
    private val logger = LoggerFactory.getLogger(OverpassLocationProvider::class.java)
    private val requests = Semaphore(MAX_PARALLEL_SEARCHES, true)
    private val servers = properties.servers.map { server ->
        server to createHttpClient(server.url, properties.connectTimeoutMs, properties.readTimeoutMs)
    }

    override fun describePoint(latitude: Double, longitude: Double): FoundLocation = geocoder.describePoint(latitude, longitude)
    override fun findCity(latitude: Double, longitude: Double): FoundLocation = geocoder.findCity(latitude, longitude)
    override fun findCities(query: String): List<FoundLocation> = geocoder.findCities(query)

    override fun findPlaces(query: String, city: FoundLocation): List<FoundLocation> = geocoder.findPlaces(query, city)

    override fun findNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        tags: Map<String, String>,
        name: String?,
    ): List<FoundLocation> {
        RouteHelper.validateCoordinates(latitude, longitude)
        require(radiusMeters in 100..PlaceSearchRules.nearbyRadiusLimit(tags)) { "Error: Invalid search radius." }
        PlaceSearchRules.validate(tags, name)
        val area = "around:$radiusMeters,$latitude,$longitude"
        val cuisine = tags["cuisine"]
        val airport = tags["aeroway"] == "aerodrome"
        val filters = tagFilters(tags - "cuisine") + if (airport && name == null) """["iata"]""" else ""
        val selection = if (cuisine == null) {
            "nwr($area)$filters;"
        } else {
            val foodVenues = if ("amenity" in tags) "" else """["amenity"~"^(cafe|restaurant|fast_food|food_court|ice_cream)$"]"""
            val prefix = "nwr($area)$filters$foodVenues"
            val cuisinePattern = quote("(^|;)[[:space:]]*$cuisine[[:space:]]*(;|$)")
            val servingDish = "$prefix[cuisine~$cuisinePattern];$prefix[${quote("food:$cuisine")}=${quote("yes")}];"
            if (cuisine == "ice_cream" && "amenity" !in tags && "shop" !in tags) {
                val nearby = "nwr($area)$filters"
                servingDish + """$nearby["amenity"="ice_cream"];$nearby["shop"="ice_cream"];"""
            } else {
                servingDish
            }
        }
        val start = RoutePoint(latitude, longitude)
        val isPark = tags["leisure"] == "park"
        val geometry = if (isPark) "body bb" else "center tags"
        val namedMall = tags["shop"] == "mall" && name != null
        val transportHub = airport ||
            tags["railway"] == "station" ||
            tags["amenity"] == "bus_station" ||
            tags["aeroway"] == "terminal"
        val places = if (namedMall || transportHub) {
            try {
                geoapifyPlaces.findNearby(latitude, longitude, radiusMeters, tags, name).orEmpty()
            } catch (_: ExternalServiceException) {
                emptyList()
            }
        } else {
            emptyList()
        }.ifEmpty {
            try {
                val matches = search("[out:json][timeout:15][maxsize:67108864];($selection);out $geometry 1000;", latitude, longitude, name)
                if (matches.isEmpty() && cuisine == "ice_cream") {
                    geoapifyPlaces.findNearby(latitude, longitude, radiusMeters, tags, name).orEmpty()
                } else {
                    matches
                }
            } catch (_: OverpassUnavailable) {
                geoapifyPlaces.findNearby(latitude, longitude, radiusMeters, tags, name)
                    ?: throw ExternalServiceException("Error: Overpass place search failed.")
            }
        }
        return places
            .filter { RouteHelper.distanceBetween(start, RoutePoint(it.latitude, it.longitude)) <= radiusMeters }
            .sortedBy { RouteHelper.distanceBetween(start, RoutePoint(it.latitude, it.longitude)) }
            .take(20)
            .also { logger.info("Place search completed: tags={}, named={}, results={}", tags, name != null, it.size) }
    }

    private fun tagFilters(tags: Map<String, String>): String =
        tags.entries.joinToString("") { (key, value) -> "[${quote(key)}=${quote(value)}]" }

    private fun quote(value: String): String = mapper.writeValueAsString(value)

    private fun normalizeName(value: String): String = value.lowercase().replace('ё', 'е').filter { it.isLetterOrDigit() }

    private fun requestElements(query: String, latitude: Double, longitude: Double): JsonNode = cache.getOrLoad(query) {
        requests.acquire()
        try {
            requestFromServers(query, latitude, longitude)
        } finally {
            requests.release()
        }
    }

    private fun requestFromServers(query: String, latitude: Double, longitude: Double): JsonNode {
        for ((server, client) in servers) {
            if (!server.covers(latitude, longitude)) continue
            try {
                val response = client.post().uri("/interpreter")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(LinkedMultiValueMap<String, String>().apply { add("data", query) })
                    .header("User-Agent", "TravelPlanner/2.0")
                    .retrieve().body(JsonNode::class.java)
                val elements = response?.get("elements")
                if (elements != null && elements.isArray && !response.has("remark")) return elements
                logger.warn("Overpass server {} returned an incomplete response; trying the next server", server.url)
            } catch (error: RestClientResponseException) {
                if (error.statusCode.value() != 429 && !error.statusCode.is5xxServerError) {
                    throw ExternalServiceException("Error: Overpass returned HTTP ${error.statusCode.value()}.")
                }
                logger.warn("Overpass server {} returned HTTP {}; trying the next server", server.url, error.statusCode.value())
            } catch (_: RestClientException) {
                logger.warn("Overpass server {} could not complete the request; trying the next server", server.url)
            }
        }
        throw OverpassUnavailable()
    }

    private fun search(query: String, latitude: Double, longitude: Double, nameFilter: String?): List<FoundLocation> {
        val elements = requestElements(query, latitude, longitude)
        val normalizedFilter = nameFilter?.let { normalizeName(it) }
        return elements.mapNotNull { element ->
            val tags = element.path("tags")
            if (normalizedFilter != null &&
                (
                    normalizedFilter.isEmpty() ||
                        listOf("name", "name:ru", "name:en", "alt_name", "brand").none {
                            normalizeName(tags.path(it).asString("")).contains(normalizedFilter)
                        }
                    )
            ) {
                return@mapNotNull null
            }
            val bounds = element.path("bounds").takeIf { it.isObject }?.let {
                LocationBounds(
                    it.path("minlon").asDouble(),
                    it.path("minlat").asDouble(),
                    it.path("maxlon").asDouble(),
                    it.path("maxlat").asDouble(),
                )
            }
            val center = if (element.path("type").asString() == "node") element else element.path("center")
            if (bounds == null && (!center.path("lat").isNumber || !center.path("lon").isNumber)) return@mapNotNull null
            val latitude = bounds?.let { (it.south + it.north) / 2 } ?: center.path("lat").asDouble()
            val longitude = bounds?.let { (it.west + it.east) / 2 } ?: center.path("lon").asDouble()
            if (!latitude.isFinite() ||
                latitude !in -90.0..90.0 ||
                !longitude.isFinite() ||
                longitude !in -180.0..180.0
            ) {
                return@mapNotNull null
            }
            val address = tags.path("addr:full").asString("").ifBlank {
                listOf("addr:city", "addr:street", "addr:housenumber").map {
                    tags.path(it).asString("")
                }.filter { it.isNotBlank() }.joinToString(", ")
            }
            val name = tags.path("name:ru").asString("").ifBlank { tags.path("name").asString("") }
                .ifBlank { tags.path("brand").asString("") }.ifBlank { address }
            if (name.isBlank()) return@mapNotNull null
            FoundLocation(
                "osm:${element.path("type").asString()}:${element.path("id").asLong()}",
                name,
                address.ifBlank {
                    name
                },
                latitude,
                longitude,
                bounds,
            )
        }.distinctBy { it.id }
    }

    private class OverpassUnavailable : RuntimeException()

    private companion object {
        const val MAX_PARALLEL_SEARCHES = 3
    }
}
