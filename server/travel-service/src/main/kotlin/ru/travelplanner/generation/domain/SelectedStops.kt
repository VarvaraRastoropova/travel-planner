package ru.travelplanner.generation.domain

import ru.travelplanner.locations.domain.FoundLocation

data class SelectedStops(val places: List<FoundLocation>, val minimumCount: Int)
