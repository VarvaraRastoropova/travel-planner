package ru.travelplanner.routes.domain

import java.util.UUID

interface RouteRepository {
    fun save(route: SavedRoute): SavedRoute
    fun update(route: SavedRoute, version: Long): SavedRoute
    fun delete(tripId: UUID, routeId: UUID)
    fun findAll(tripId: UUID): List<SavedRoute>
    fun findById(tripId: UUID, routeId: UUID): SavedRoute?
}
