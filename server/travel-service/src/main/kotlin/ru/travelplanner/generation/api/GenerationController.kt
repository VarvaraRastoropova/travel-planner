package ru.travelplanner.generation.api

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.generation.application.GenerationService
import ru.travelplanner.generation.domain.GenerationJob
import java.net.URI
import java.security.Principal
import java.util.UUID

@RestController
class GenerationController(private val service: GenerationService) {
    @PostMapping("/api/trips/{tripId}/generations")
    fun create(
        @PathVariable tripId: UUID,
        @RequestBody request: GenerateRouteRequest,
        principal: Principal,
    ): ResponseEntity<GenerationJob> {
        val job = service.create(tripId, UUID.fromString(principal.name), request.name, request.text, request.latitude, request.longitude)
        return ResponseEntity.accepted().location(URI.create("/api/generations/${job.id}")).body(job)
    }

    @GetMapping("/api/generations/{id}")
    fun get(@PathVariable id: UUID, principal: Principal): GenerationJob = service.get(id, UUID.fromString(principal.name))
}
