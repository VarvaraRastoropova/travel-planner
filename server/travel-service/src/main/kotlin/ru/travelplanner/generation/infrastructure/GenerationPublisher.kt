package ru.travelplanner.generation.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import ru.travelplanner.generation.domain.GenerationRepository
import java.util.concurrent.TimeUnit

@Component
@ConditionalOnProperty(name = ["generation.enabled"], havingValue = "true", matchIfMissing = true)
class GenerationPublisher(
    private val jobs: GenerationRepository,
    private val kafka: KafkaTemplate<String, String>,
    @Value("\${generation.topic}") private val topic: String,
    @Value("\${generation.lease-seconds}") private val leaseSeconds: Long,
) {
    private val logger = LoggerFactory.getLogger(GenerationPublisher::class.java)

    @Scheduled(fixedDelayString = "\${generation.publish-delay-ms}")
    fun publish() {
        try {
            jobs.recoverExpired(leaseSeconds)
            jobs.pending().forEach { id ->
                kafka.send(topic, id.toString(), id.toString()).get(10, TimeUnit.SECONDS)
                jobs.markPublished(id)
            }
        } catch (error: Exception) {
            logger.warn("Generation publication failed; pending requests will be retried: {}", error.javaClass.simpleName)
        }
    }
}
