package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.RequiredPlaceResolver
import ru.travelplanner.generation.domain.RouteStopSelector
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

class RequiredPlacesTest {
    private val start = RoutePoint(55.7535908, 37.6215013)
    private val mausoleum = FoundLocation("lenin", "Vladimir Lenin's Mausoleum", "Red Square, Moscow", 55.7537311, 37.6199018)
    private val duplicate = mausoleum.copy(id = "lenin-duplicate", latitude = 55.753629, longitude = 37.619744)
    private val otherMausoleum = FoundLocation("erlanger", "Мавзолей Эрлангеров", "Lefortovo, Moscow", 55.769331, 37.7063868)
    private val cafe = FoundLocation("pushkin", "Пушкинъ", "Red Square 3, Moscow", 55.7546584, 37.6212906)
    private val otherCafe = FoundLocation("kurnik", "Kurnik", "Ветошный переулок, Moscow", 55.7551528, 37.6220302)

    @Test
    fun keepsNamedPlaceBeforeAdditionalRecommendations() {
        val stops = RouteStopSelector.select(start, listOf(mausoleum), listOf(listOf(cafe, otherCafe)), 6)
        assertEquals(listOf(mausoleum, cafe), stops)
    }

    @Test
    fun acceptsOnlyNamedPlacesWithoutGenericCategories() {
        val stops = RouteStopSelector.select(start, listOf(mausoleum), emptyList(), 6)
        assertEquals(listOf(mausoleum), stops)
    }

    @Test
    fun doesNotDuplicateTheSameRequiredPlace() {
        val stops = RouteStopSelector.select(start, listOf(mausoleum, mausoleum), emptyList(), 6)
        assertEquals(listOf(mausoleum), stops)
    }

    @Test
    fun doesNotAddAnotherPlaceWhenRequiredStopAlreadyMatchesCategory() {
        val stops = RouteStopSelector.select(start, listOf(mausoleum), listOf(listOf(mausoleum)), 1)
        assertEquals(listOf(mausoleum), stops)
    }

    @Test
    fun selectsTwoDifferentPlacesForTwoVisits() {
        val duplicateCafe = cafe.copy(id = "duplicate-cafe")
        val groups = listOf(listOf(cafe, duplicateCafe, otherCafe))
        val stops = RouteStopSelector.select(start, emptyList(), groups, 6, visitCounts = listOf(2))
        assertEquals(listOf(cafe, otherCafe), stops)
    }

    @Test
    fun rejectsTooManyNecessaryStopsInsteadOfDroppingRequiredPlace() {
        assertThrows(IllegalArgumentException::class.java) {
            RouteStopSelector.select(start, listOf(mausoleum), listOf(listOf(cafe)), 1)
        }
    }

    @Test
    fun choosesNearestLandmarkAndExcludesDistantPlaces() {
        val resolved = RequiredPlaceResolver.resolve("мавзолей", listOf(mausoleum, duplicate, otherMausoleum), start, 1000.0)
        assertEquals(mausoleum, resolved)
    }

    @Test
    fun rejectsMissingRequiredPlace() {
        assertThrows(NotFoundException::class.java) { RequiredPlaceResolver.resolve("мавзолей", emptyList(), start, 1000.0) }
    }

    @Test
    fun choosesNearestWhenSeveralRequiredPlacesMatch() {
        val place = RequiredPlaceResolver.resolve("мавзолей", listOf(otherMausoleum, mausoleum), start, 10000.0)
        assertEquals(mausoleum, place)
    }

    @Test
    fun rejectsRequiredPlaceOutsideWalkingDistance() {
        assertThrows(NotFoundException::class.java) {
            RequiredPlaceResolver.resolve("мавзолей", listOf(otherMausoleum), start, 1000.0)
        }
    }
}
