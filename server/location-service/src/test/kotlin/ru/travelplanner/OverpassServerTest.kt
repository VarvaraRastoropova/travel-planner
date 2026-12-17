package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.infrastructure.OverpassServer

class OverpassServerTest {
    private val europe = OverpassServer("https://ovp.dresel.systems/api", LocationBounds(-10.0, 45.0, 40.0, 70.0))

    @Test
    fun usesEuropeanBackupForSaintPetersburgAndMoscow() {
        assertTrue(europe.covers(59.9387, 30.3162))
        assertTrue(europe.covers(55.7505, 37.6175))
    }

    @Test
    fun doesNotUseEuropeanDatabaseForTokyoOrNewYork() {
        assertFalse(europe.covers(35.6762, 139.6503))
        assertFalse(europe.covers(40.7128, -74.0060))
    }

    @Test
    fun globalServerAcceptsLocationsOutsideEurope() {
        assertTrue(OverpassServer("https://overpass.private.coffee/api").covers(35.6762, 139.6503))
    }
}
