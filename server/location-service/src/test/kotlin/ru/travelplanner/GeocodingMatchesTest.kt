package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.locations.domain.LocationBounds
import ru.travelplanner.locations.infrastructure.GeocodingMatches

class GeocodingMatchesTest {
    private val square = FoundLocation(
        "palace-square",
        "Дворцовая площадь",
        "Санкт-Петербург, 191186",
        59.9391464,
        30.3157574,
        LocationBounds(30.3136801, 59.9381641, 30.3174121, 59.9400737),
    )
    private val segment = FoundLocation(
        "palace-square-street",
        "Дворцовая площадь",
        "Санкт-Петербург, 190107",
        59.9381317,
        30.3127429,
        LocationBounds(30.3121155, 59.9373914, 30.3127836, 59.9386157),
    )

    @Test
    fun recognizesAdjacentSegmentsOfPalaceSquare() {
        assertTrue(GeocodingMatches.sameStreet(square, segment))
        assertTrue(GeocodingMatches.sameStreet(segment, square))
    }

    @Test
    fun keepsDistantPlacesWithTheSameNameSeparate() {
        val other = square.copy(latitude = 59.96, bounds = LocationBounds(30.313, 59.959, 30.317, 59.961))
        assertFalse(GeocodingMatches.sameStreet(square, other))
    }

    @Test
    fun doesNotMergeDifferentNamesOrPlacesWithoutGeometry() {
        assertFalse(GeocodingMatches.sameStreet(square, segment.copy(name = "Другая площадь")))
        assertFalse(GeocodingMatches.sameStreet(square, segment.copy(bounds = null)))
    }
}
