package ru.travelplanner

import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import ru.travelplanner.grpc.GrpcServerLifecycle
import ru.travelplanner.grpc.LocationApiGrpc
import ru.travelplanner.grpc.NearbyQuery
import ru.travelplanner.grpc.Point
import java.util.concurrent.TimeUnit

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = [
        "grpc.port=0",
        "overpass.servers[0].url=http://127.0.0.1:1",
        "overpass.servers[1].url=http://127.0.0.1:2",
        "overpass.servers[2].url=http://127.0.0.1:3",
        "overpass.connect-timeout-ms=100",
        "overpass.read-timeout-ms=100",
    ],
)
class OverpassFailureTest {
    @Autowired private lateinit var server: GrpcServerLifecycle

    @Tag("external")
    @Test
    fun findsHardwareStoresAndTeremokWhenAllOverpassServersAreUnavailable() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val stub = LocationApiGrpc.newBlockingStub(channel)
            val center = Point.newBuilder().setLatitude(59.938732).setLongitude(30.316229)
            val stores = stub.withDeadlineAfter(15, TimeUnit.SECONDS).findNearby(
                NearbyQuery.newBuilder().setCenter(center).setRadiusMeters(5000).putTags("shop", "doityourself").build(),
            )
            val restaurants = stub.withDeadlineAfter(15, TimeUnit.SECONDS).findNearby(
                NearbyQuery.newBuilder().setCenter(center).setRadiusMeters(5000)
                    .putTags("amenity", "fast_food").setName("Теремок").build(),
            )
            assertTrue(stores.locationsList.isNotEmpty())
            assertTrue(restaurants.locationsList.isNotEmpty())
            assertTrue(restaurants.locationsList.all { it.name.contains("Теремок", ignoreCase = true) })
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun returnsControlledGrpcErrorWhenOverpassIsUnavailable() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val error = assertThrows(StatusRuntimeException::class.java) {
                LocationApiGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS)
                    .findNearby(
                        NearbyQuery.newBuilder().setCenter(Point.newBuilder().setLatitude(59.9387).setLongitude(30.3162))
                            .setRadiusMeters(5000).putTags("amenity", "hookah_lounge").build(),
                    )
            }
            assertEquals(Status.Code.FAILED_PRECONDITION, error.status.code)
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
}
