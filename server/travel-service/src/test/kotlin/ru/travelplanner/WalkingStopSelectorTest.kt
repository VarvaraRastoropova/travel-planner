package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import ru.travelplanner.generation.domain.WalkingStopSelector
import ru.travelplanner.locations.domain.FoundLocation
import ru.travelplanner.routes.domain.RoutePoint

class WalkingStopSelectorTest {
    private val start = RoutePoint(59.9387, 30.3162)
    private val nearby = FoundLocation("nearby", "Nearby park", "", 59.9390, 30.3162)
    private val farther = FoundLocation("farther", "Farther park", "", 59.9482, 30.3162)

    @Test
    fun selectsAStopThatFillsRemainingWalkingTimeInsteadOfAlwaysChoosingNearest() {
        assertEquals(farther, WalkingStopSelector.next(listOf(start), listOf(nearby, farther), emptySet(), 1200.0))
    }

    @Test
    fun doesNotRetryRejectedCandidatesOrReturnToAnExistingStop() {
        val duplicate = nearby.copy(id = "duplicate", latitude = start.latitude)
        assertEquals(nearby, WalkingStopSelector.next(listOf(start), listOf(duplicate, nearby, farther), setOf("farther"), 1200.0))
    }

    @Test
    fun insertsASightOnTheWayAndKeepsTheFinalStop() {
        val finish = RoutePoint(59.9587, 30.3162)
        val isolated = farther.copy(id = "isolated", latitude = 60.0082)
        val insertion = WalkingStopSelector.insertion(
            listOf(start, finish),
            listOf(isolated, nearby, farther),
            emptySet(),
            addedSeconds = 0.0,
            finishAtLastStop = true,
        )
        assertEquals(farther to 1, insertion)
        assertNull(WalkingStopSelector.insertion(listOf(start, finish), listOf(isolated), emptySet(), 1200.0, true))
    }

    @Test
    fun finishesWhenThereAreNoNewCandidates() {
        assertNull(WalkingStopSelector.next(listOf(start), listOf(farther), setOf("farther"), 1200.0))
    }
}
