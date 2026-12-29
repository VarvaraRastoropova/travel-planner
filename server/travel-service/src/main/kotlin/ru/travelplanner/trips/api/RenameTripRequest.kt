package ru.travelplanner.trips.api

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RenameTripRequest(
    @field:NotBlank
    @field:Size(max = 120)
    val name: String,

    @field:Min(0)
    val version: Long,
)
