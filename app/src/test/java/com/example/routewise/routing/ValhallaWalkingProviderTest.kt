package com.example.routewise.routing

import com.google.gson.JsonParser
import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValhallaWalkingProviderTest {
    private val same = Coordinate(0.0, 0.0)
    private val source = Coordinate(0.0, 0.0)
    private val target = Coordinate(0.0, 0.002)

    private class FakeTransport(private val responses: ArrayDeque<WalkingHttpResponse>) : WalkingHttpTransport {
        val requests = mutableListOf<WalkingHttpRequest>()
        override suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse {
            requests += request
            return responses.removeFirst()
        }
    }

    private class FakeClock(var now: Long = 0) : ProviderClock {
        val sleeps = mutableListOf<Long>()
        override fun nowMillis(): Long = now
        override suspend fun sleep(millis: Long) {
            sleeps += millis
            now += millis
        }
    }

    private fun response(status: Int = 200, body: String = routeBody(), headers: Map<String, String> = emptyMap()) =
        WalkingHttpResponse(status, headers, body)

    private fun routeBody(shape: String = "????") =
        """{"trip":{"summary":{"time":12.5,"length":0.2},"legs":[{"shape":"$shape"}]}}"""

    private fun config(
        maxGap: Double = 25.0,
        maxRetries: Int = 0,
        cacheTtl: Long = 0,
        requestInterval: Long = 0,
        baseUri: URI = URI("https://routing.example"),
    ) = ValhallaWalkingProviderConfig(
        baseUri = baseUri,
        clientId = "routewise-tests",
        userAgent = "RouteWiseTests/1.0",
        requestIntervalMillis = requestInterval,
        maxEndpointSnapGapMeters = maxGap,
        sourceId = "test-provider",
        maxRetries = maxRetries,
        cacheTtlMillis = cacheTtl,
    )

    @Test fun routeGetsOrderedCoordinatesAndReturnsDecodedGeometryWithProvenance() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(response())))
        val provider = ValhallaWalkingProvider(config(), transport)
        val result = provider.route(same, same) as WalkingRouteResult.Success
        val request = transport.requests.single()
        val json = URLDecoder.decode(request.url.substringAfter("?json="), Charsets.UTF_8.name())
        val body = JsonParser.parseString(json).asJsonObject
        val locations = body.getAsJsonArray("locations")
        val directions = body.getAsJsonObject("directions_options")

        assertEquals(WalkingHttpMethod.GET, request.method)
        assertEquals("", request.body)
        assertEquals("route", URI(request.url).path.substringAfterLast('/'))
        assertEquals(0.0, locations[0].asJsonObject.get("lat").asDouble, 0.0)
        assertEquals(0.0, locations[1].asJsonObject.get("lon").asDouble, 0.0)
        assertEquals(5, locations[0].asJsonObject.get("radius").asInt)
        assertEquals("pedestrian", body.get("costing").asString)
        assertEquals("km", directions.get("units").asString)
        assertEquals("en", directions.get("language").asString)
        assertEquals(12.5, result.route.leg.durationSeconds, 0.0)
        assertEquals(200.0, result.route.leg.distanceMeters, 0.0)
        assertEquals(listOf(same, same), result.route.geometry)
        assertEquals(TimingEvidence.ESTIMATE, result.route.leg.timingProvenance?.evidence)
        assertEquals("test-provider", result.route.leg.timingProvenance?.sources?.single()?.id)
    }

    @Test fun routeRejectsEndpointSnapsBeyondConfiguredLimit() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(response())))
        val provider = ValhallaWalkingProvider(config(maxGap = 10.0), transport)
        assertEquals(WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded), provider.route(source, target))
    }

    @Test fun noPathIsDistinctFromProviderFailureAndClientErrorsAreNotRetried() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            response(400, """{"error_code":442,"error":"No path could be found for input"}""")
        )))
        val provider = ValhallaWalkingProvider(config(maxRetries = 3), transport)
        assertEquals(WalkingRouteResult.NoRoute, provider.route(source, target))
        assertEquals(1, transport.requests.size)
    }

    @Test fun matrixPreservesDirectionAndParsesUnreachableCellsAndSnapEvidence() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(response(200, """
            {"sources_to_targets":[[
              {"time":12.5,"distance":0.2,"begin_lat":0.0,"begin_lon":0.0,"end_lat":0.0,"end_lon":0.002},
              {"time":null,"distance":null}
            ]]}
        """.trimIndent()))))
        val provider = ValhallaWalkingProvider(config(), transport)
        val result = provider.matrix(listOf(source), listOf(target, same)) as WalkingMatrixResult.Success
        val request = JsonParser.parseString(transport.requests.single().body).asJsonObject
        val cells = result.rows.single()

        assertEquals(listOf(target, same), request.getAsJsonArray("targets").map {
            Coordinate(it.asJsonObject.get("lat").asDouble, it.asJsonObject.get("lon").asDouble)
        })
        assertEquals(12.5, (cells[0] as WalkingEstimate.Reachable).leg.durationSeconds, 0.0)
        assertTrue((cells[0] as WalkingEstimate.Reachable).snapAssessment is SnapAssessment.Assessed)
        assertEquals(WalkingEstimate.NoRoute, cells[1])
    }

    @Test fun unsupportedMatrixIsTypedAndCanBeSafelyDetectedForFallback() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(response(404, """{"error":"unknown action"}"""))))
        val provider = ValhallaWalkingProvider(config(), transport)
        assertEquals(WalkingMatrixResult.Failure(WalkingError.Unsupported), provider.matrix(listOf(source), listOf(target)))
    }

    @Test fun retriesOnlyTransientFailuresAndUsesRetryAfter() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            response(503, """{"error":"busy"}""", mapOf("Retry-After" to "2")),
            response(200, routeBody()),
        )))
        val clock = FakeClock()
        val provider = ValhallaWalkingProvider(config(maxRetries = 1), transport, clock)
        assertTrue(provider.route(same, same) is WalkingRouteResult.Success)
        assertEquals(2, transport.requests.size)
        assertEquals(listOf(2_000L), clock.sleeps)
    }

    @Test fun cacheReuseIsDirectionalAndExpires() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(response(), response(), response())))
        val clock = FakeClock(now = 100)
        val provider = ValhallaWalkingProvider(config(maxGap = 1_000.0, cacheTtl = 1_000), transport, clock)
        provider.route(source, target)
        provider.route(source, target)
        provider.route(target, source)
        assertEquals(2, transport.requests.size)
        clock.now += 1_000
        provider.route(source, target)
        assertEquals(3, transport.requests.size)
    }

    @Test fun queuedRequestsArePacedAfterThePreviousRequestFinishes() = runBlocking {
        val clock = FakeClock()
        val releaseFirst = CompletableDeferred<Unit>()
        val starts = mutableListOf<Long>()
        val transport = object : WalkingHttpTransport {
            override suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse {
                starts += clock.now
                if (starts.size == 1) releaseFirst.await()
                return response()
            }
        }
        val provider = ValhallaWalkingProvider(
            config(requestInterval = 1_000).copy(maxConcurrentRequests = 1),
            transport,
            clock,
        )
        val first = async(start = CoroutineStart.UNDISPATCHED) { provider.route(same, same) }
        val second = async(start = CoroutineStart.UNDISPATCHED) { provider.route(same, same) }
        val third = async(start = CoroutineStart.UNDISPATCHED) { provider.route(same, same) }
        assertEquals(listOf(0L), starts)
        clock.now = 5_000
        releaseFirst.complete(Unit)
        first.await()
        second.await()
        third.await()
        assertEquals(listOf(0L, 5_000L, 6_000L), starts)
    }

    @Test fun rateLimitResponseIsReturnedWithoutRetries() = runBlocking {
        val transport = FakeTransport(ArrayDeque(listOf(
            response(429, "{}"),
            response(429, "{}"),
        )))
        val provider = ValhallaWalkingProvider(config(maxRetries = 0), transport)
        assertEquals(WalkingRouteResult.Failure(WalkingError.RateLimited), provider.route(source, target))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.RateLimited), provider.matrix(listOf(source), listOf(target)))
        assertEquals(2, transport.requests.size)
    }

    @Test fun publicDemoRequiresExplicitLowLoadPolicy() {
        val publicUri = URI("https://valhalla1.openstreetmap.de")
        assertTrue(runCatching { config(baseUri = publicUri) }.exceptionOrNull() is IllegalArgumentException)
        val accepted = ValhallaWalkingProviderConfig(
            baseUri = publicUri,
            clientId = "routewise-tests",
            userAgent = "RouteWiseTests/1.0",
            requestIntervalMillis = 1_000,
            maxEndpointSnapGapMeters = 25.0,
            sourceId = "test-provider",
            maxConcurrentRequests = 1,
            maxRetries = 0,
            cacheTtlMillis = 0,
        )
        assertEquals(publicUri, accepted.baseUri)
        assertTrue(runCatching { accepted.copy(requestIntervalMillis = 999) }.exceptionOrNull() is IllegalArgumentException)
    }
}
