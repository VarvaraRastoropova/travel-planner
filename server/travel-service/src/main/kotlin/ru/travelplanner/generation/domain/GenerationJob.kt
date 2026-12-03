package ru.travelplanner.generation.domain

import java.time.Instant
import java.util.UUID

data class GenerationJob(
    val id: UUID,
    val userId: UUID,
    val tripId: UUID,
    val name: String,
    val text: String,
    val latitude: Double?,
    val longitude: Double?,
    val status: String,
    val routeId: UUID?,
    val error: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
