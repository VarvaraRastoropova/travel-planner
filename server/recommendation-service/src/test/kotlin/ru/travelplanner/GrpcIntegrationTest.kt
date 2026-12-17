package ru.travelplanner

import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import ru.travelplanner.grpc.GrpcServerLifecycle
import java.util.concurrent.TimeUnit

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = ["grpc.port=0", "geoapify.api-key=", "groq.api-key="])
class GrpcIntegrationTest {
    @Autowired private lateinit var server: GrpcServerLifecycle

    @Test
    fun returnsExternalFailureWhenKeyIsMissing() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val stub = ru.travelplanner.grpc.RecommendationApiGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS)
            val error =
                assertThrows(StatusRuntimeException::class.java) {
                    stub.parse(ru.travelplanner.grpc.Query.newBuilder().setText("Walk in Moscow").build())
                }
            assertEquals(Status.Code.FAILED_PRECONDITION, error.status.code)
            assertTrue(error.status.description.orEmpty().contains("not configured"))
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun returnsValidationErrorOverRealGrpcConnection() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val stub = ru.travelplanner.grpc.RecommendationApiGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS)
            val error =
                assertThrows(StatusRuntimeException::class.java) {
                    stub.parse(ru.travelplanner.grpc.Query.newBuilder().setText("").build())
                }
            assertEquals(Status.Code.INVALID_ARGUMENT, error.status.code)
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
}
