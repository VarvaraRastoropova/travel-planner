package ru.travelplanner.client

import kotlin.test.*
import ru.travelplanner.client.presentation.*

class InputValidationTest {
    @Test
    fun validatesEmail() {
        assertNull(emailError(" traveller@example.com "))
        assertNotNull(emailError("traveller"))
        assertNotNull(emailError("a b@example.com"))
    }

    @Test
    fun validatesPasswordBytes() {
        assertNull(passwordError("password123"))
        assertNotNull(passwordError("short"))
        assertNotNull(passwordError("я".repeat(37)))
    }

    @Test
    fun validatesNamesAndWishes() {
        assertNotNull(nameError("   "))
        assertNull(nameError("Прогулка"))
        assertNotNull(nameError("a".repeat(121)))
        assertNotNull(wishesError(" "))
        assertNotNull(wishesError("a".repeat(2001)))
    }

}
