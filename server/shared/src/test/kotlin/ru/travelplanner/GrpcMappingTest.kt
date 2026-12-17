package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.TravelPreferences
import ru.travelplanner.locations.domain.LocationQueries
import ru.travelplanner.routes.domain.PlaceSearch
import ru.travelplanner.routes.domain.Preferences

class GrpcMappingTest {
    @Test
    fun preservesRequiredPlacesThroughProtobufSerialization() {
        val preferences =
            Preferences(
                "Москва",
                "Красная площадь",
                180,
                5.0,
                listOf("кафе"),
                listOf("мавзолей"),
                listOf(
                    PlaceSearch(
                        "кафе",
                        mapOf(
                            "amenity" to "cafe",
                        ),
                    ),
                ),
            )
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun readsEmptyRequiredPlacesFromOlderProtobufMessage() {
        val message = TravelPreferences.newBuilder().setDurationMinutes(120).setMaxDistanceKm(5.0).addInterests("parks").build()
        assertEquals(emptyList<String>(), GrpcMapping.preferences(message).requiredPlaces)
    }

    @Test
    fun preservesSpecificVenueFilters() {
        val preferences =
            Preferences(
                "Питер",
                null,
                180,
                5.0,
                listOf("пышки", "книжный"),
                searches = listOf(
                    PlaceSearch("пышки", mapOf("amenity" to "fast_food"), "Пышеч"),
                    PlaceSearch("местная еда", mapOf("cuisine" to "regional"), foodNameHint = "Крендел"),
                    PlaceSearch(
                        "книжный",
                        mapOf(
                            "shop" to "books",
                        ),
                    ),
                ),
            )
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun preservesWalkingDurationIntent() {
        val preferences = Preferences("Санкт-Петербург", null, 30, 5.0, listOf("прогулка"), walkingOnly = true)
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun preservesThatDefaultTimeAndDistanceWereNotSpecified() {
        val preferences =
            Preferences("Калининград", null, 30, 5.0, listOf("трдельники"), durationSpecified = false, distanceSpecified = false)
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun preservesStartingVenueSeparatelyFromDestinations() {
        val start = PlaceSearch("hardware store", mapOf("shop" to "doityourself"))
        val destination = PlaceSearch("food", mapOf("amenity" to "fast_food"), "Теремок")
        val preferences =
            Preferences("Санкт-Петербург", null, 30, 5.0, listOf("food"), searches = listOf(destination), startingSearch = start)
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun preservesReturnToStartAndMultipleVisits() {
        val preferences = Preferences(
            city = "Великий Новгород",
            locationQuery = null,
            durationMinutes = 240,
            maxDistanceKm = 20.0,
            interests = listOf("еда"),
            searches = listOf(PlaceSearch("еда", mapOf("amenity" to "restaurant"), visits = 2)),
            returnToStart = true,
        )
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun normalizesKnownCityNicknamesWithoutChangingOtherQueries() {
        assertEquals("Санкт-Петербург", LocationQueries.city(" Питер "))
        assertEquals("Санкт-Петербург", LocationQueries.city("СПб"))
        assertEquals("Москва", LocationQueries.city("Мск"))
        assertEquals("London", LocationQueries.city("London"))
    }
}
