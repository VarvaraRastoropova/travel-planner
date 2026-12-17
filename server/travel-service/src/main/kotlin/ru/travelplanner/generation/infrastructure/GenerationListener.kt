package ru.travelplanner.generation.infrastructure

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import ru.travelplanner.generation.application.GenerationWorker
import java.util.UUID

@Component
@ConditionalOnProperty(name = ["generation.enabled"], havingValue = "true", matchIfMissing = true)
class GenerationListener(private val worker: GenerationWorker) {
    @KafkaListener(topics = ["\${generation.topic}"], groupId = "route-generation")
    fun receive(id: String) {
        worker.process(UUID.fromString(id))
    }
}
