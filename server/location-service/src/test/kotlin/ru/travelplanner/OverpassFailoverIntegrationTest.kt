package ru.travelplanner

import io.grpc.ManagedChannelBuilder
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
        "geoapify.api-key=",
        "overpass.servers[0].url=http://127.0.0.1:1",
        "overpass.servers[1].url=https://ovp.dresel.systems/api",
    ],
)
@Tag("external")
class OverpassFailoverIntegrationTest {
    @Autowired private lateinit var server: GrpcServerLifecycle

    @Test
    fun findsRealHookahLoungesThroughBackupWhenPrimaryIsUnavailable() {
        val channel = ManagedChannelBuilder.forAddress("localhost", server.actualPort).usePlaintext().build()
        try {
            val places = LocationApiGrpc.newBlockingStub(channel).withDeadlineAfter(70, TimeUnit.SECONDS)
                .findNearby(
                    NearbyQuery.newBuilder().setCenter(Point.newBuilder().setLatitude(59.9387).setLongitude(30.3162))
                        .setRadiusMeters(5000).putTags("amenity", "hookah_lounge").build(),
                ).locationsList
            assertTrue(places.isNotEmpty())
            assertTrue(places.all { it.id.startsWith("osm:") && it.name.isNotBlank() })
            assertTrue(places.any { !it.name.contains("кальян", ignoreCase = true) })
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
}
