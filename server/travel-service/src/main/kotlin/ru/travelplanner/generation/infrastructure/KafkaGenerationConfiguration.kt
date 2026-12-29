package ru.travelplanner.generation.infrastructure

import org.apache.kafka.clients.admin.NewTopic
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory
import org.springframework.kafka.core.ConsumerFactory
import org.springframework.kafka.listener.ContainerProperties
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff

@Configuration
@ConditionalOnProperty(name = ["generation.enabled"], havingValue = "true", matchIfMissing = true)
class KafkaGenerationConfiguration {
    @Bean
    fun generationTopic(@Value("\${generation.topic}") topic: String): NewTopic = NewTopic(topic, 2, 1.toShort())

    @Bean
    fun kafkaListenerContainerFactory(
        consumerFactory: ConsumerFactory<String, String>,
    ): ConcurrentKafkaListenerContainerFactory<String, String> {
        val factory = ConcurrentKafkaListenerContainerFactory<String, String>()
        factory.setConsumerFactory(consumerFactory)
        factory.setConcurrency(2)
        factory.containerProperties.ackMode = ContainerProperties.AckMode.RECORD
        factory.containerProperties.setShutdownTimeout(240000)
        factory.setCommonErrorHandler(DefaultErrorHandler(FixedBackOff(2000, Long.MAX_VALUE)))
        return factory
    }
}
