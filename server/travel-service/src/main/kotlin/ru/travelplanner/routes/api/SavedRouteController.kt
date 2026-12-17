package ru.travelplanner.routes.api

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.routes.application.RouteService
import ru.travelplanner.routes.domain.SavedRoute
import java.security.Principal
import java.util.UUID

@RestController
@RequestMapping("/api/trips/{tripId}/routes")
class SavedRouteController(private val routeService: RouteService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@PathVariable tripId: UUID, @RequestBody request: CreateRouteRequest, principal: Principal): SavedRoute =
        routeService.create(tripId, request.name, request.points, UUID.fromString(principal.name))

    @GetMapping
    fun findAll(@PathVariable tripId: UUID, principal: Principal): List<SavedRoute> =
        routeService.findAll(tripId, UUID.fromString(principal.name))

    @GetMapping("/{routeId}")
    fun get(@PathVariable tripId: UUID, @PathVariable routeId: UUID, principal: Principal): SavedRoute =
        routeService.get(tripId, routeId, UUID.fromString(principal.name))

    @PutMapping("/{routeId}")
    fun update(
        @PathVariable tripId: UUID,
        @PathVariable routeId: UUID,
        @RequestBody request: UpdateRouteRequest,
        principal: Principal,
    ): SavedRoute = routeService.update(tripId, routeId, request.name, request.points, request.version, UUID.fromString(principal.name))

    @PatchMapping("/{routeId}/name")
    fun rename(
        @PathVariable tripId: UUID,
        @PathVariable routeId: UUID,
        @RequestBody request: RenameRouteRequest,
        principal: Principal,
    ): SavedRoute = routeService.rename(tripId, routeId, request.name, request.version, UUID.fromString(principal.name))

    @DeleteMapping("/{routeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable tripId: UUID, @PathVariable routeId: UUID, principal: Principal) {
        routeService.delete(tripId, routeId, UUID.fromString(principal.name))
    }
}
