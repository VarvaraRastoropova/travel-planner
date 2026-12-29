package ru.travelplanner.locations.infrastructure

import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Component
class OverpassCache(properties: OverpassProperties) {
    private val lifetime = TimeUnit.SECONDS.toNanos(properties.cacheSeconds)
    private val entries = ConcurrentHashMap<String, CachedPlaces>()

    fun getOrLoad(query: String, load: () -> JsonNode): JsonNode {
        if (lifetime <= 0) return load()
        if (entries.size >= MAX_ENTRIES && !entries.containsKey(query)) {
            entries.entries.minByOrNull { it.value.createdAt }?.let { entries.remove(it.key, it.value) }
        }
        val entry = entries.compute(query) { _, cached ->
            if (cached != null && System.nanoTime() - cached.createdAt < lifetime) {
                cached
            } else {
                CachedPlaces(load(), System.nanoTime())
            }
        }
        return checkNotNull(entry).elements
    }

    private data class CachedPlaces(val elements: JsonNode, val createdAt: Long)

    private companion object {
        const val MAX_ENTRIES = 64
    }
}
