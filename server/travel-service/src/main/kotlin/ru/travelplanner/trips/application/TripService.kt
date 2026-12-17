package ru.travelplanner.trips.application

import org.springframework.stereotype.Service
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.trips.domain.Trip
import ru.travelplanner.trips.domain.TripRepository
import java.util.UUID

@Service
class TripService(private val tripRepository: TripRepository) {
    fun create(name: String, userId: UUID): Trip {
        val preparedName = prepareName(name)
        return tripRepository.create(preparedName, userId)
    }

    fun findAll(userId: UUID): List<Trip> = tripRepository.findAll(userId)

    fun get(id: UUID, userId: UUID): Trip = tripRepository.findById(id, userId) ?: throw NotFoundException("Error: Trip not found.")

    fun rename(id: UUID, name: String, version: Long, userId: UUID): Trip {
        val preparedName = prepareName(name)
        require(version >= 0) {
            "Error: Trip version must not be negative."
        }

        return tripRepository.rename(id, preparedName, version, userId)
    }

    fun delete(id: UUID, userId: UUID) {
        tripRepository.delete(id, userId)
    }

    private fun prepareName(name: String): String {
        val preparedName = name.trim()
        require(preparedName.length in 1..120) {
            "Error: Trip name must contain between 1 and 120 characters."
        }

        return preparedName
    }
}
