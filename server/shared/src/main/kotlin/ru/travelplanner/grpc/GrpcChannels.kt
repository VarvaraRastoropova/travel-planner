package ru.travelplanner.grpc

import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import java.util.concurrent.TimeUnit

object GrpcChannels {
    fun create(target: String): ManagedChannel {
        val retry = mapOf(
            "maxAttempts" to 2.0,
            "initialBackoff" to "0.5s",
            "maxBackoff" to "1s",
            "backoffMultiplier" to 2.0,
            "retryableStatusCodes" to listOf("UNAVAILABLE"),
        )
        val method = mapOf("name" to listOf(emptyMap<String, String>()), "retryPolicy" to retry)
        return ManagedChannelBuilder.forTarget(target).usePlaintext()
            .defaultServiceConfig(mapOf("methodConfig" to listOf(method))).enableRetry().build()
    }

    fun close(channel: ManagedChannel) {
        channel.shutdown()
        if (!channel.awaitTermination(50, TimeUnit.SECONDS)) channel.shutdownNow()
    }
}
