package ru.travelplanner.generation.application

import org.springframework.stereotype.Service
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.generation.domain.GenerationJob
import ru.travelplanner.generation.domain.GenerationRepository
import ru.travelplanner.helpers.RouteHelper
import ru.travelplanner.trips.domain.TripRepository
import java.time.Instant
import java.util.UUID

@Service
class GenerationService(private val jobs: GenerationRepository, private val trips: TripRepository) {
    fun create(tripId: UUID, userId: UUID, name: String, text: String, latitude: Double?, longitude: Double?): GenerationJob {
        require(name.trim().length in 1..120) { "Error: Route name must contain between 1 and 120 characters." }
        require(text.trim().length in 1..2000) { "Error: Text must contain between 1 and 2000 characters." }
        require((latitude == null) == (longitude == null)) { "Error: Latitude and longitude must be provided together." }
        if (latitude != null && longitude != null) RouteHelper.validateCoordinates(latitude, longitude)
        if (trips.findById(tripId, userId) == null) throw NotFoundException("Error: Trip not found.")
        val now = Instant.now()
        return jobs.create(
            GenerationJob(
                id = UUID.randomUUID(),
                userId = userId,
                tripId = tripId,
                name = name.trim(),
                text = text.trim(),
                latitude = latitude,
                longitude = longitude,
                status = "PENDING",
                routeId = null,
                error = null,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    fun get(id: UUID, userId: UUID): GenerationJob {
        val job = jobs.findById(id)
        if (job == null || job.userId != userId) throw NotFoundException("Error: Generation request not found.")
        return job
    }
}
