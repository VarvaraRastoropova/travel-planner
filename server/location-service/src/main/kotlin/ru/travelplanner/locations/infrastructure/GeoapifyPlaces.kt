package ru.travelplanner.locations.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClientException
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.infrastructure.createHttpClient
import ru.travelplanner.locations.domain.FoundLocation
import tools.jackson.databind.JsonNode

@Component
class GeoapifyPlaces(@Value("\${geoapify.base-url}") baseUrl: String, @Value("\${geoapify.api-key}") private val apiKey: String) {
    private val client = createHttpClient(baseUrl, 3000, 7000)
    private val logger = LoggerFactory.getLogger(GeoapifyPlaces::class.java)

    fun findNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        tags: Map<String, String>,
        name: String?,
    ): List<FoundLocation>? {
        if (apiKey.isBlank()) return null
        val cuisine = tags["cuisine"]
        val category = if (cuisine != null) {
            cuisineCategories[cuisine] ?: "catering"
        } else {
            tags.entries.firstNotNullOfOrNull { categories[it.key to it.value] }
                ?: when {
                    "shop" in tags -> "commercial"
                    "leisure" in tags -> "leisure"
                    else -> return null
                }
        }
        logger.info("Searching Geoapify Places for {}", category)

        val response = try {
            client.get().uri { builder ->
                builder.path("/v2/places")
                    .queryParam("categories", category)
                    .queryParam("filter", "circle:$longitude,$latitude,$radiusMeters")
                    .queryParam("bias", "proximity:$longitude,$latitude")
                    .queryParam("limit", 40)
                    .queryParam("lang", "ru")
                    .queryParam("apiKey", apiKey)
                if (name != null) builder.queryParam("name", "{name}")
                builder.build(if (name == null) emptyMap<String, String>() else mapOf("name" to name))
            }.retrieve().body(JsonNode::class.java)
        } catch (_: RestClientException) {
            throw ExternalServiceException("Error: Overpass and Geoapify place search failed.")
        }

        val features = response?.get("features")
        if (features == null || !features.isArray) {
            throw ExternalServiceException("Error: Overpass and Geoapify place search failed.")
        }

        return features.mapNotNull { feature ->
            val place = feature.path("properties")
            val raw = place.path("datasource").path("raw")
            if (tags["aeroway"] == "aerodrome" && name == null && raw.path("iata").asString("").isBlank()) return@mapNotNull null
            if (!tags.all { (key, value) -> matchesTag(raw, key, value) }) return@mapNotNull null
            if (
                cuisine != null &&
                raw.path("amenity").asString("") !in foodVenues &&
                !(cuisine == "ice_cream" && raw.path("shop").asString("") == "ice_cream")
            ) {
                return@mapNotNull null
            }
            toLocation(place)
        }.distinctBy { it.id }
    }

    private fun matchesTag(raw: JsonNode, key: String, value: String): Boolean {
        val tag = raw.path(key).asString("")
        if (key != "cuisine") return tag == value
        return tag.split(';').any { it.trim() == value } ||
            raw.path("food:$value").asString("") == "yes" ||
            value == "ice_cream" &&
            listOf("amenity", "shop").any { raw.path(it).asString("") == "ice_cream" }
    }

    private fun toLocation(place: JsonNode): FoundLocation? {
        val raw = place.path("datasource").path("raw")
        val id = place.path("place_id").asString("")
        val osmType = raw.path("osm_type").asString("")
        val osmId = raw.path("osm_id").asLong()
        val name = place.path("name").asString("").ifBlank { raw.path("brand").asString("") }
        val latitude = place.path("lat")
        val longitude = place.path("lon")
        if (id.isBlank() || name.isBlank() || !latitude.isNumber || !longitude.isNumber) return null
        val lat = latitude.asDouble()
        val lon = longitude.asDouble()
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null

        return FoundLocation(
            id = if (osmType in setOf("node", "way", "relation") && osmId > 0) "osm:$osmType:$osmId" else id,
            name = name,
            address = place.path("formatted").asString("").ifBlank { name },
            latitude = lat,
            longitude = lon,
        )
    }

    private companion object {
        val foodVenues = setOf("cafe", "restaurant", "fast_food", "food_court", "ice_cream")
        val cuisineCategories = mapOf(
            "burger" to "catering.fast_food.burger,catering.restaurant.burger",
            "ice_cream" to "catering.ice_cream",
        )
        val categories = mapOf(
            ("railway" to "station") to "public_transport.train",
            ("amenity" to "bus_station") to "public_transport.bus",
            ("aeroway" to "aerodrome") to "airport",
            ("aeroway" to "terminal") to "airport.terminal",
            ("amenity" to "cafe") to "catering.cafe",
            ("amenity" to "ice_cream") to "catering.ice_cream",
            ("shop" to "ice_cream") to "commercial.food_and_drink.ice_cream",
            ("amenity" to "restaurant") to "catering.restaurant",
            ("amenity" to "fast_food") to "catering.fast_food",
            ("amenity" to "cinema") to "entertainment.cinema",
            ("shop" to "books") to "commercial.books",
            ("shop" to "mall") to "commercial.shopping_mall",
            ("shop" to "bakery") to "commercial.food_and_drink.bakery",
            ("shop" to "doityourself") to "commercial.houseware_and_hardware.doityourself",
            ("leisure" to "park") to "leisure.park",
            ("leisure" to "sauna") to "leisure.spa.sauna",
            ("leisure" to "bowling_alley") to "entertainment.bowling_alley",
            ("tourism" to "attraction") to "tourism.attraction",
            ("tourism" to "aquarium") to "entertainment.aquarium",
            ("tourism" to "museum") to "entertainment.museum",
            ("tourism" to "theme_park") to "entertainment.theme_park",
            ("tourism" to "zoo") to "entertainment.zoo",
        )
    }
}
