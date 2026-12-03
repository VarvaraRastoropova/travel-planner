package ru.travelplanner.generation.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import ru.travelplanner.generation.domain.GenerationJob
import ru.travelplanner.generation.domain.GenerationRepository
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

@Repository
class JdbcGenerationRepository(private val jdbc: JdbcTemplate, private val routes: RouteRepository) : GenerationRepository {
    override fun create(job: GenerationJob): GenerationJob {
        jdbc.update(
            "INSERT INTO generation_jobs (id, user_id, trip_id, name, text, latitude, longitude, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            job.id, job.userId, job.tripId, job.name, job.text, job.latitude, job.longitude, job.status,
            Timestamp.from(
                job.createdAt,
            ),
            Timestamp.from(job.updatedAt),
        )
        return job
    }

    override fun findById(id: UUID): GenerationJob? = jdbc.query("SELECT * FROM generation_jobs WHERE id = ?", { row, _ ->
        read(row)
    }, id).firstOrNull()

    override fun pending(): List<UUID> = jdbc.query(
        "SELECT id FROM generation_jobs WHERE status = 'PENDING' AND published_at IS NULL ORDER BY created_at LIMIT 20",
        { row, _ -> row.getObject("id", UUID::class.java) },
    )

    override fun markPublished(id: UUID) {
        jdbc.update("UPDATE generation_jobs SET published_at = CURRENT_TIMESTAMP WHERE id = ?", id)
    }

    override fun recoverExpired(leaseSeconds: Long) {
        jdbc.update(
            "UPDATE generation_jobs SET status = 'PENDING', published_at = NULL, updated_at = CURRENT_TIMESTAMP WHERE status = 'PROCESSING' AND updated_at < CURRENT_TIMESTAMP - (? * INTERVAL '1 second')",
            leaseSeconds,
        )
    }

    @Transactional
    override fun claim(id: UUID): GenerationJob? {
        val count = jdbc.update(
            "UPDATE generation_jobs SET status = 'PROCESSING', updated_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 'PENDING'",
            id,
        )
        return if (count == 1) findById(id) else null
    }

    @Transactional
    override fun complete(job: GenerationJob, route: SavedRoute) {
        val current = jdbc.query("SELECT status FROM generation_jobs WHERE id = ? FOR UPDATE", { row, _ ->
            row.getString("status")
        }, job.id).firstOrNull()
        if (current != "PROCESSING") return
        if (routes.findById(route.tripId, route.id) == null) routes.save(route)
        jdbc.update(
            "UPDATE generation_jobs SET status = 'COMPLETED', route_id = ?, error = NULL, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
            route.id,
            job.id,
        )
    }

    override fun fail(id: UUID, message: String) {
        jdbc.update(
            "UPDATE generation_jobs SET status = 'FAILED', error = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 'PROCESSING'",
            message.take(1000),
            id,
        )
    }

    private fun read(row: ResultSet): GenerationJob = GenerationJob(
        id = row.getObject("id", UUID::class.java),
        userId = row.getObject("user_id", UUID::class.java),
        tripId = row.getObject("trip_id", UUID::class.java),
        name = row.getString("name"),
        text = row.getString("text"),
        latitude = row.getObject("latitude", Double::class.javaObjectType),
        longitude = row.getObject("longitude", Double::class.javaObjectType),
        status = row.getString("status"),
        routeId = row.getObject("route_id", UUID::class.java),
        error = row.getString("error"),
        createdAt = row.getTimestamp("created_at").toInstant(),
        updatedAt = row.getTimestamp("updated_at").toInstant(),
    )
}
