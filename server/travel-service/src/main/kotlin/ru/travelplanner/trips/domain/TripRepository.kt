package ru.travelplanner.trips.domain

import java.util.UUID

interface TripRepository {
    fun create(name: String, userId: UUID): Trip
    fun findAll(userId: UUID): List<Trip>
    fun findById(id: UUID, userId: UUID): Trip?
    fun rename(id: UUID, name: String, version: Long, userId: UUID): Trip
    fun delete(id: UUID, userId: UUID)
}
