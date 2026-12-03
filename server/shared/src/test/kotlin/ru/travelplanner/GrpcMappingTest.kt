package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ru.travelplanner.grpc.GrpcMapping
import ru.travelplanner.grpc.TravelPreferences
import ru.travelplanner.routes.domain.Preferences

class GrpcMappingTest {
    @Test
    fun preservesRequiredPlacesThroughProtobufSerialization() {
        val preferences = Preferences("Москва", "Красная площадь", 180, 5.0, listOf("кафе"), listOf("catering.cafe"), listOf("мавзолей"))
        val message = TravelPreferences.parseFrom(GrpcMapping.preferences(preferences).toByteArray())
        assertEquals(preferences, GrpcMapping.preferences(message))
    }

    @Test
    fun readsEmptyRequiredPlacesFromOlderProtobufMessage() {
        val message = TravelPreferences.newBuilder().setDurationMinutes(120).setMaxDistanceKm(5.0).addInterests("parks").build()
        assertEquals(emptyList<String>(), GrpcMapping.preferences(message).requiredPlaces)
    }
}
