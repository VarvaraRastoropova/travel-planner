package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import ru.travelplanner.locations.domain.PlaceSearchRules

class PlaceSearchRulesTest {
    @Test
    fun rejectsQuerySyntaxInTagKeysAndControlCharactersInValues() {
        assertThrows(IllegalArgumentException::class.java) { PlaceSearchRules.validate(mapOf("amenity][out" to "cafe"), null) }
        assertThrows(IllegalArgumentException::class.java) { PlaceSearchRules.validate(mapOf("amenity" to "cafe\n"), null) }
        assertThrows(IllegalArgumentException::class.java) { PlaceSearchRules.validate(emptyMap(), null) }
    }
}
