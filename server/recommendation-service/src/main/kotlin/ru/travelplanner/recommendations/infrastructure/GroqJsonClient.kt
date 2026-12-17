package ru.travelplanner.recommendations.infrastructure

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.infrastructure.HttpRequests
import ru.travelplanner.infrastructure.createHttpClient
import tools.jackson.databind.JsonNode

@Component
class GroqJsonClient(
    @Value("\${http.connect-timeout-ms}") connectTimeout: Int,
    @Value("\${http.read-timeout-ms}") readTimeout: Int,
    @Value("\${groq.base-url}") baseUrl: String,
    @Value("\${groq.api-key}") private val apiKey: String,
    @Value("\${groq.model}") private val model: String,
    @Value("\${groq.max-completion-tokens}") private val maxCompletionTokens: Int,
) {
    private val client = createHttpClient(baseUrl, connectTimeout, readTimeout)

    fun complete(text: String, instructions: String): String {
        if (apiKey.isBlank()) throw ExternalServiceException("Error: Groq API key is not configured.")
        val request = mutableMapOf<String, Any>(
            "model" to model,
            "messages" to listOf(
                mapOf("role" to "system", "content" to instructions),
                mapOf("role" to "user", "content" to text),
            ),
            "response_format" to mapOf("type" to "json_object"),
            "temperature" to 0,
            "max_completion_tokens" to maxCompletionTokens,
        )

        if (model.startsWith("qwen/")) {
            request["reasoning_effort"] = "none"
        }

        val response = HttpRequests.execute {
            client.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer $apiKey")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(JsonNode::class.java)
        }

        val choice = response?.path("choices")?.path(0)

        if (choice?.path("finish_reason")?.asString() != "stop") {
            throw ExternalServiceException("Error: Groq did not return a complete response.")
        }

        val content = choice.path("message").path("content").asString()

        if (content.isBlank()) {
            throw ExternalServiceException("Error: Groq returned an empty response.")
        }

        return content
    }
}
