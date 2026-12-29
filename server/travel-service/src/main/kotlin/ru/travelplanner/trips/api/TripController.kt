package ru.travelplanner.trips.api

import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.trips.application.TripService
import ru.travelplanner.trips.domain.Trip
import java.net.URI
import java.security.Principal
import java.util.UUID

@RestController
@RequestMapping("/api/trips")
class TripController(private val tripService: TripService) {
    @PostMapping
    fun create(@Valid @RequestBody request: CreateTripRequest, principal: Principal): ResponseEntity<Trip> {
        val trip = tripService.create(request.name, UUID.fromString(principal.name))
        return ResponseEntity.created(URI.create("/api/trips/${trip.id}")).body(trip)
    }

    @GetMapping
    fun findAll(principal: Principal): List<Trip> = tripService.findAll(UUID.fromString(principal.name))

    @GetMapping("/{tripId}")
    fun get(@PathVariable tripId: UUID, principal: Principal): Trip = tripService.get(tripId, UUID.fromString(principal.name))

    @PutMapping("/{tripId}")
    fun rename(@PathVariable tripId: UUID, @Valid @RequestBody request: RenameTripRequest, principal: Principal): Trip =
        tripService.rename(tripId, request.name, request.version, UUID.fromString(principal.name))

    @DeleteMapping("/{tripId}")
    fun delete(@PathVariable tripId: UUID, principal: Principal): ResponseEntity<Void> {
        tripService.delete(tripId, UUID.fromString(principal.name))
        return ResponseEntity.noContent().build()
    }
}
