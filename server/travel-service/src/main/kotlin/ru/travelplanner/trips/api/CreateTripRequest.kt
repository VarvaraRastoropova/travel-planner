package ru.travelplanner.trips.api

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateTripRequest(
    @field:NotBlank
    @field:Size(max = 120)
    val name: String,
)
