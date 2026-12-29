package ru.travelplanner.generation.application

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import ru.travelplanner.errors.TravelPlannerException
import ru.travelplanner.generation.domain.GenerationRepository
import ru.travelplanner.routes.domain.SavedRoute
import java.time.Instant
import java.util.UUID

@Service
class GenerationWorker(
    private val jobs: GenerationRepository,
    private val planner: RoutePlanner,
    @Value("\${generation.timeout-seconds}") private val timeout: Long,
) {
    private val logger = LoggerFactory.getLogger(GenerationWorker::class.java)

    fun process(id: UUID) {
        val job = jobs.claim(id) ?: return
        logger.info("Generation started: jobId={}, tripId={}", id, job.tripId)
        try {
            val result = runBlocking { withTimeout(timeout * 1000) { planner.plan(job) } }
            val route = SavedRoute(job.id, job.tripId, job.name, result.first, result.second, Instant.now())
            jobs.complete(job, route)
            logger.info("Generation completed: jobId={}, routeId={}", id, route.id)
        } catch (error: CancellationException) {
            if (error !is TimeoutCancellationException) throw error
            logger.warn("Generation timed out: jobId={}", id)
            jobs.fail(id, "Error: Route generation timed out.")
        } catch (error: Exception) {
            val message = when (error) {
                is TravelPlannerException, is IllegalArgumentException -> error.message ?: "Error: Route generation failed."
                else -> "Error: Route generation failed. Please try again later."
            }
            logger.error("Generation failed: jobId={}", id, error)
            jobs.fail(id, message)
        }
    }
}
