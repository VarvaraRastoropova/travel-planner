package ru.travelplanner.routes.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import ru.travelplanner.errors.ConflictException
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.routes.domain.CalculatedRoute
import ru.travelplanner.routes.domain.RoutePoint
import ru.travelplanner.routes.domain.RouteRepository
import ru.travelplanner.routes.domain.SavedRoute
import tools.jackson.databind.json.JsonMapper
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

@Repository
class JdbcRouteRepository(private val jdbcTemplate: JdbcTemplate, private val objectMapper: JsonMapper) : RouteRepository {
    @Transactional
    override fun save(route: SavedRoute): SavedRoute {
        val trips = jdbcTemplate.query(
            "SELECT id FROM trips WHERE id = ? FOR KEY SHARE",
            { row, _ -> row.getObject("id", UUID::class.java) },
            route.tripId,
        )

        if (trips.isEmpty()) {
            throw NotFoundException("Error: Trip not found.")
        }

        jdbcTemplate.update(
            "INSERT INTO routes (id, trip_id, name, points, preview, created_at) VALUES (?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?)",
            route.id,
            route.tripId,
            route.name,
            objectMapper.writeValueAsString(route.points),
            objectMapper.writeValueAsString(route.preview),
            Timestamp.from(route.createdAt),
        )

        return route
    }

    override fun update(route: SavedRoute, version: Long): SavedRoute {
        val count = jdbcTemplate.update(
            "UPDATE routes SET name = ?, points = CAST(? AS jsonb), preview = CAST(? AS jsonb), version = version + 1 WHERE id = ? AND trip_id = ? AND version = ?",
            route.name,
            objectMapper.writeValueAsString(route.points),
            objectMapper.writeValueAsString(route.preview),
            route.id,
            route.tripId,
            version,
        )
        if (count == 0) {
            if (findById(route.tripId, route.id) == null) throw NotFoundException("Error: Route not found.")
            throw ConflictException("Error: Route has already been modified. Please reload it.")
        }
        return route.copy(version = version + 1)
    }

    override fun delete(tripId: UUID, routeId: UUID) {
        if (jdbcTemplate.update("DELETE FROM routes WHERE id = ? AND trip_id = ?", routeId, tripId) == 0) {
            throw NotFoundException("Error: Route not found.")
        }
    }

    override fun findAll(tripId: UUID): List<SavedRoute> = jdbcTemplate.query(
        "SELECT * FROM routes WHERE trip_id = ? ORDER BY created_at DESC, id",
        { row, _ -> readRoute(row) },
        tripId,
    )

    override fun findById(tripId: UUID, routeId: UUID): SavedRoute? {
        val routes = jdbcTemplate.query(
            "SELECT * FROM routes WHERE trip_id = ? AND id = ?",
            { row, _ -> readRoute(row) },
            tripId,
            routeId,
        )

        return routes.firstOrNull()
    }

    private fun readRoute(row: ResultSet): SavedRoute = SavedRoute(
        id = row.getObject("id", UUID::class.java),
        tripId = row.getObject("trip_id", UUID::class.java),
        name = row.getString("name"),
        points = objectMapper.readValue(
            row.getString("points"),
            Array<RoutePoint>::class.java,
        ).toList(),
        preview = objectMapper.readValue(
            row.getString("preview"),
            CalculatedRoute::class.java,
        ),
        createdAt = row.getTimestamp("created_at").toInstant(),
        version = row.getLong("version"),
    )
}
