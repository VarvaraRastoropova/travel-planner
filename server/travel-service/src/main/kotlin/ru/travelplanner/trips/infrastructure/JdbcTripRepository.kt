package ru.travelplanner.trips.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import ru.travelplanner.errors.ConflictException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.trips.domain.Trip
import ru.travelplanner.trips.domain.TripRepository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class JdbcTripRepository(private val jdbcTemplate: JdbcTemplate) : TripRepository {
    override fun create(name: String, userId: UUID): Trip {
        val trip = Trip(
            id = UUID.randomUUID(),
            name = name,
            version = 0L,
            createdAt = Instant.now(),
        )

        jdbcTemplate.update(
            "INSERT INTO trips (id, name, version, created_at, user_id) VALUES (?, ?, ?, ?, ?)",
            trip.id,
            trip.name,
            trip.version,
            Timestamp.from(trip.createdAt),
            userId,
        )

        return trip
    }

    override fun findAll(userId: UUID): List<Trip> = jdbcTemplate.query("SELECT * FROM trips WHERE user_id = ? ORDER BY created_at DESC", {
            row,
            _,
        ->
        readTrip(row)
    }, userId)

    override fun findById(id: UUID, userId: UUID): Trip? {
        val trips = jdbcTemplate.query(
            "SELECT * FROM trips WHERE id = ? AND user_id = ?",
            { row, _ -> readTrip(row) },
            id,
            userId,
        )

        return trips.firstOrNull()
    }

    @Transactional
    override fun rename(id: UUID, name: String, version: Long, userId: UUID): Trip {
        val updatedRows = jdbcTemplate.update(
            "UPDATE trips SET name = ?, version = version + 1 WHERE id = ? AND version = ? AND user_id = ?",
            name,
            id,
            version,
            userId,
        )

        if (updatedRows == 0) {
            if (findById(id, userId) == null) {
                throw NotFoundException("Error: Trip not found.")
            }

            throw ConflictException("Error: The trip has already been modified. Please reload it.")
        }

        return findById(id, userId) ?: throw NotFoundException("Error: Trip not found.")
    }

    override fun delete(id: UUID, userId: UUID) {
        val deletedRows = jdbcTemplate.update("DELETE FROM trips WHERE id = ? AND user_id = ?", id, userId)

        if (deletedRows == 0) {
            throw NotFoundException("Error: Trip not found.")
        }
    }

    private fun readTrip(row: ResultSet): Trip = Trip(
        id = row.getObject("id", UUID::class.java),
        name = row.getString("name"),
        version = row.getLong("version"),
        createdAt = row.getTimestamp("created_at").toInstant(),
    )
}
