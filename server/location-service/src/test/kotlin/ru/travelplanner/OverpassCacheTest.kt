package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import ru.travelplanner.locations.infrastructure.OverpassCache
import ru.travelplanner.locations.infrastructure.OverpassProperties
import tools.jackson.databind.json.JsonMapper

class OverpassCacheTest {
    private val elements = JsonMapper.builder().build().readTree("[]")

    @Test
    fun reusesSuccessfulSearchesInsteadOfCallingTheServerAgain() {
        val cache = OverpassCache(OverpassProperties(emptyList(), 100, 100))
        var calls = 0
        repeat(2) {
            assertEquals(
                elements,
                cache.getOrLoad("same search") {
                    calls++
                    elements
                },
            )
        }
        assertEquals(1, calls)
    }

    @Test
    fun doesNotCacheFailedSearches() {
        val cache = OverpassCache(OverpassProperties(emptyList(), 100, 100))
        assertThrows(IllegalStateException::class.java) { cache.getOrLoad("retry") { error("Request failed") } }
        assertEquals(elements, cache.getOrLoad("retry") { elements })
    }

    @Test
    fun canDisableCaching() {
        val cache = OverpassCache(OverpassProperties(emptyList(), 100, 100, 0))
        var calls = 0
        repeat(2) {
            cache.getOrLoad("uncached") {
                calls++
                elements
            }
        }
        assertEquals(2, calls)
    }
}
