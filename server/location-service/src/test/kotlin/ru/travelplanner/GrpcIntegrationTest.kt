package ru.travelplanner

import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import ru.travelplanner.grpc.GrpcServerLifecycle
import java.util.concurrent.TimeUnit

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = ["grpc.port=0", "geoapify.api-key=", "groq.api-key="])
class GrpcIntegrationTest {
    @Autowired private lateinit var server: GrpcServerLifecycle

    @Test
    fun returnsValidationErrorOverRealGrpcConnection() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val stub = ru.travelplanner.grpc.LocationApiGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS)
            val error =
                assertThrows(StatusRuntimeException::class.java) {
                    stub.calculate(
                        ru.travelplanner.grpc.RoutePoints.newBuilder().addPoints(
                            ru.travelplanner.grpc.Point.newBuilder().setLatitude(100.0),
                        ).build(),
                    )
                }
            assertEquals(Status.Code.INVALID_ARGUMENT, error.status.code)
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
}
