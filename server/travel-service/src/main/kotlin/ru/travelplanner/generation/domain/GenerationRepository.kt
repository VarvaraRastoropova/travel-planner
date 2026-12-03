package ru.travelplanner.generation.domain

import ru.travelplanner.routes.domain.SavedRoute
import java.util.UUID

interface GenerationRepository {
    fun create(job: GenerationJob): GenerationJob
    fun findById(id: UUID): GenerationJob?
    fun pending(): List<UUID>
    fun markPublished(id: UUID)
    fun recoverExpired(leaseSeconds: Long)
    fun claim(id: UUID): GenerationJob?
    fun complete(job: GenerationJob, route: SavedRoute)
    fun fail(id: UUID, message: String)
}
