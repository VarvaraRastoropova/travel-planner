package ru.travelplanner.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientResponseException

object HttpRequests {
    private val logger = LoggerFactory.getLogger(HttpRequests::class.java)

    fun <T> execute(action: () -> T): T {
        try {
            return action()
        } catch (error: RestClientResponseException) {
            if (!error.statusCode.is5xxServerError) throw error
            logger.warn("External HTTP request returned {}; retrying once", error.statusCode.value())
        } catch (_: ResourceAccessException) {
            logger.warn("External HTTP request failed to connect; retrying once")
        }
        Thread.sleep(500)
        return action()
    }
}
