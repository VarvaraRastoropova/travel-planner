package ru.travelplanner.client

import kotlin.test.Test
import kotlin.test.assertEquals
import ru.travelplanner.client.presentation.formatDate
import ru.travelplanner.client.presentation.formatWalkingDuration

class DisplayFormattingTest {
    @Test
    fun formatsServerTimestamps() {
        assertEquals("13.12.2026", formatDate("2026-12-13T10:27:31.123Z"))
        assertEquals("02.01.2027", formatDate("2027-01-02"))
    }

    @Test
    fun formatsWalkingTimeInHoursAndMinutes() {
        assertEquals("3 ч 46 мин", formatWalkingDuration(226.4 * 60))
        assertEquals("1 ч", formatWalkingDuration(3600.0))
        assertEquals("25 мин", formatWalkingDuration(1500.0))
    }

    @Test
    fun handlesMissingDate() {
        assertEquals("Дата не указана", formatDate(""))
    }
}
