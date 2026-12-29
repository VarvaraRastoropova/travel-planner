package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.domain.LocationSelection
import ru.travelplanner.routes.domain.RoutePoint

class LocationSelectionTest {
    private val city = FoundLocation("spb", "Saint Petersburg", "", 59.9387, 30.3162, LocationBounds(30.0, 59.7, 30.6, 60.1))

    @Test
    fun choosesClosestMatchingPlaceRegardlessOfResultOrder() {
        val nearby = FoundLocation("near", "Cathedral", "", 59.939, 30.3162)
        val distant = nearby.copy(id = "far", latitude = 60.0)
        assertEquals(nearby, LocationSelection.nearest(listOf(distant, nearby), RoutePoint(city.latitude, city.longitude)))
    }

    @Test
    fun usesCurrentPositionWhenItIsInsideTheRequestedCity() {
        assertEquals(RoutePoint(59.95, 30.32), LocationSelection.reference(city, 59.95, 30.32))
    }

    @Test
    fun usesRequestedCityWhenSimulatorCoordinatesAreInAnotherCountry() {
        assertEquals(RoutePoint(city.latitude, city.longitude), LocationSelection.reference(city, 37.785834, -122.406417))
    }

    @Test
    fun returnsNoMatchOnlyWhenCandidatesAreEmpty() {
        assertNull(LocationSelection.nearest(emptyList(), RoutePoint(city.latitude, city.longitude)))
    }
}
