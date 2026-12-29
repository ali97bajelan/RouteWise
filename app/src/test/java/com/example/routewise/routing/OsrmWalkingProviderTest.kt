package com.example.routewise.routing

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsrmWalkingProviderTest {
    private val source = Coordinate(35.0, 51.0)
    private val target = Coordinate(35.0, 51.001)
    private val valid = """{"code":"Ok","routes":[{"duration":42.5,"distance":90.0,"geometry":{"coordinates":[[51.0,35.0],[51.001,35.0]]}}]}"""

    private class FakeClock : ProviderClock {
        var now = 0L
        val sleeps = mutableListOf<Long>()
        override fun nowMillis() = now
        override suspend fun sleep(millis: Long) { sleeps += millis; now += millis }
    }

    private class FakeTransport(private val reply: suspend () -> WalkingHttpResponse) : WalkingHttpTransport {
        val requests = mutableListOf<WalkingHttpRequest>()
        override suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse {
            requests += request
            return reply()
        }
    }

    @Test fun cachedReverseLegUsesItsOwnGeometry() = runBlocking {
        val calls = mutableListOf<Pair<Coordinate, Coordinate>>()
        val delegate = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls += source to target
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(10.0, 20.0), listOf(source, target)))
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val provider = CachedWalkingProvider(delegate, FakeClock())
        val forward = provider.route(source, target) as WalkingRouteResult.Success
        val reverse = provider.route(target, source) as WalkingRouteResult.Success
        assertEquals(listOf(source, target), forward.route.geometry)
        assertEquals(listOf(target, source), reverse.route.geometry)
        assertEquals(forward, provider.route(source, target))
        assertEquals(reverse, provider.route(target, source))
        assertEquals(listOf(source to target, target to source), calls)
    }

    @Test fun cachesOnlySuccessfulExactDirectionalLegsForFifteenMinutes() = runBlocking {
        val clock = FakeClock()
        var status = 503
        val transport = FakeTransport { WalkingHttpResponse(status, emptyMap(), valid) }
        val provider = CachedWalkingProvider(OsrmWalkingProvider(transport, clock), clock)
        assertTrue(provider.route(source, target) is WalkingRouteResult.Failure)
        status = 200
        val success = provider.route(source, target)
        assertTrue(success is WalkingRouteResult.Success)
        assertEquals(success, provider.route(source, target))
        assertEquals(2, transport.requests.size)
        provider.route(target, source)
        provider.route(source, target.copy(longitude = 51.001001))
        assertEquals(4, transport.requests.size)
        clock.now += 15 * 60_000L
        provider.route(source, target)
        assertEquals(5, transport.requests.size)
    }

    @Test fun parsesDirectionalGeometryAndPacesRequests() = runBlocking {
        val clock = FakeClock()
        val transport = FakeTransport { WalkingHttpResponse(200, emptyMap(), valid) }
        val provider = OsrmWalkingProvider(transport, clock)
        val result = provider.route(source, target) as WalkingRouteResult.Success
        assertEquals(listOf(source, target), result.route.geometry)
        assertEquals(42.5, result.route.leg.durationSeconds, 0.0)
        assertEquals(90.0, result.route.leg.distanceMeters, 0.0)
        assertEquals(TimingEvidence.ESTIMATE, result.route.leg.timingProvenance?.evidence)
        assertTrue(transport.requests.single().url.contains("51.0,35.0;51.001,35.0"))
        assertEquals(WalkingHttpMethod.GET, transport.requests.single().method)
        provider.route(source, target)
        assertEquals(listOf(1_000L), clock.sleeps)
    }

    @Test fun matrixPreservesDirectionAndEvaluatesSnapEvidence() = runBlocking {
        val clock = FakeClock()
        val body = """{"code":"Ok","durations":[[10.5,null],[30.0,40.0]],"distances":[[12.5,null],[32.0,42.0]],"sources":[{"location":[51.0,35.0]},{"location":[51.001,35.0]}],"destinations":[{"location":[51.001,35.0]},{"location":[51.0,35.0]}]}"""
        val transport = FakeTransport { WalkingHttpResponse(200, emptyMap(), body) }
        val provider = OsrmWalkingProvider(transport, clock)
        val result = provider.matrix(listOf(source, target), listOf(target, source)) as WalkingMatrixResult.Success
        val first = result.rows[0][0] as WalkingEstimate.Reachable
        assertEquals(10.5, first.leg.durationSeconds, 0.0)
        assertEquals(12.5, first.leg.distanceMeters, 0.0)
        assertEquals(TimingEvidence.ESTIMATE, first.leg.timingProvenance?.evidence)
        val snap = first.snapAssessment as SnapAssessment.Assessed
        assertEquals(0.0, snap.sourceGapMeters, 0.01)
        assertEquals(0.0, snap.targetGapMeters, 0.01)
        assertEquals(WalkingEstimate.NoRoute, result.rows[0][1])
        assertEquals(30.0, (result.rows[1][0] as WalkingEstimate.Reachable).leg.durationSeconds, 0.0)
        val request = transport.requests.single()
        assertEquals(WalkingHttpMethod.GET, request.method)
        assertTrue(request.url.contains("/table/v1/foot/51.0,35.0;51.001,35.0;51.001,35.0;51.0,35.0"))
        assertTrue(request.url.contains("sources=0;1&destinations=2;3&annotations=duration,distance"))
    }

    @Test fun matrixRejectsBadResponsesAndReportsUnavailableSnaps() = runBlocking {
        suspend fun result(body: String, status: Int = 200) = OsrmWalkingProvider(
            FakeTransport { WalkingHttpResponse(status, emptyMap(), body) }, FakeClock(),
        ).matrix(listOf(source), listOf(target))
        val validMatrix = """{"code":"Ok","durations":[[42.0]],"distances":[[90.0]],"sources":[{"location":[51.0,35.0]}],"destinations":[{"location":[51.001,35.0]}]}"""
        val missing = result(validMatrix.replace("[51.001,35.0]", "[]")) as WalkingMatrixResult.Success
        assertEquals(SnapAssessment.MissingGeometry, (missing.rows.single().single() as WalkingEstimate.Reachable).snapAssessment)
        val distant = result(validMatrix.replace("[51.001,35.0]", "[51.01,35.0]")) as WalkingMatrixResult.Success
        assertEquals(WalkingEstimate.Failure(WalkingError.SnapLimitExceeded), distant.rows.single().single())
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidResponse), result(validMatrix.replace("[[90.0]]", "[[null]]")))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidResponse), result(validMatrix.replace("[[42.0]]", "[[-1.0]]")))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidResponse), result(validMatrix.replace("[[42.0]]", "[[]]")))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.Unauthorized), result("", 403))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.RateLimited), result("", 429))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.Unsupported), result("", 404))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.Unavailable), result("", 503))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.SnapEvidenceMissing), result("""{"code":"NoSegment"}""", 400))
        assertEquals(WalkingMatrixResult.Success(listOf(listOf(WalkingEstimate.NoRoute))), result("""{"code":"NoTable"}""", 400))
    }

    @Test fun matrixSharesRoutePacingAndRejectsEmptyInputs() = runBlocking {
        val clock = FakeClock()
        var requests = 0
        val matrix = """{"code":"Ok","durations":[[42.0]],"distances":[[90.0]]}"""
        val transport = FakeTransport {
            requests++
            WalkingHttpResponse(200, emptyMap(), if (requests == 1) valid else matrix)
        }
        val provider = OsrmWalkingProvider(transport, clock)
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidRequest), provider.matrix(emptyList(), listOf(target)))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidRequest), provider.matrix(List(100) { source }, listOf(target)))
        assertTrue(provider.route(source, target) is WalkingRouteResult.Success)
        assertTrue(provider.matrix(listOf(source), listOf(target)) is WalkingMatrixResult.Success)
        assertEquals(2, requests)
        assertEquals(listOf(1_000L), clock.sleeps)
    }

    @Test fun matrixWaitsForInFlightRouteBeforeStarting() = runBlocking {
        val clock = FakeClock()
        val releaseRoute = CompletableDeferred<Unit>()
        var calls = 0
        val matrixBody = """{"code":"Ok","durations":[[42.0]],"distances":[[90.0]]}"""
        val transport = FakeTransport {
            calls++
            if (calls == 1) {
                releaseRoute.await()
                WalkingHttpResponse(200, emptyMap(), valid)
            } else {
                WalkingHttpResponse(200, emptyMap(), matrixBody)
            }
        }
        val provider = OsrmWalkingProvider(transport, clock)
        val route = async(start = CoroutineStart.UNDISPATCHED) { provider.route(source, target) }
        val matrix = async(start = CoroutineStart.UNDISPATCHED) { provider.matrix(listOf(source), listOf(target)) }
        assertEquals(1, transport.requests.size)
        releaseRoute.complete(Unit)
        assertTrue(route.await() is WalkingRouteResult.Success)
        assertTrue(matrix.await() is WalkingMatrixResult.Success)
        assertEquals(2, transport.requests.size)
        assertEquals(listOf(1_000L), clock.sleeps)
    }

    @Test fun cancellingQueuedRequestKeepsTheNextRequestSerializedAndPaced() = runBlocking {
        val clock = FakeClock()
        val releaseFirst = CompletableDeferred<Unit>()
        var calls = 0
        val transport = FakeTransport {
            calls++
            if (calls == 1) releaseFirst.await()
            WalkingHttpResponse(200, emptyMap(), valid)
        }
        val provider = OsrmWalkingProvider(transport, clock)
        val first = async(start = CoroutineStart.UNDISPATCHED) { provider.route(source, target) }
        val queued = async(start = CoroutineStart.UNDISPATCHED) { provider.route(source, target) }

        assertEquals(1, transport.requests.size)
        queued.cancel()
        queued.join()
        assertTrue(queued.isCancelled)
        releaseFirst.complete(Unit)
        assertTrue(first.await() is WalkingRouteResult.Success)
        assertTrue(provider.route(source, target) is WalkingRouteResult.Success)
        assertEquals(2, transport.requests.size)
        assertEquals(listOf(1_000L), clock.sleeps)
    }

    @Test fun distinguishesNoRouteAndProviderFailures() = runBlocking {
        suspend fun result(status: Int, body: String) = OsrmWalkingProvider(
            FakeTransport { WalkingHttpResponse(status, emptyMap(), body) }, FakeClock(),
        ).route(source, target)
        assertEquals(WalkingRouteResult.NoRoute, result(400, """{"code":"NoSegment"}"""))
        assertEquals(WalkingRouteResult.Failure(WalkingError.RateLimited), result(429, ""))
        assertEquals(WalkingRouteResult.Failure(WalkingError.Unauthorized), result(403, ""))
        assertEquals(WalkingRouteResult.Failure(WalkingError.Unavailable), result(503, ""))
        assertEquals(WalkingRouteResult.Failure(WalkingError.InvalidResponse), result(200, "{}"))
        assertEquals(WalkingRouteResult.Failure(WalkingError.InvalidResponse), result(200, """{"code":"Ok"}"""))
    }

    @Test fun rejectsBadGeometryAndDistantSnaps() = runBlocking {
        suspend fun result(body: String) = OsrmWalkingProvider(
            FakeTransport { WalkingHttpResponse(200, emptyMap(), body) }, FakeClock(),
        ).route(source, target)
        assertEquals(WalkingRouteResult.Failure(WalkingError.SnapEvidenceMissing), result(valid.replace("[51.0,35.0],[51.001,35.0]", "[51.0,35.0]")))
        assertEquals(WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded), result(valid.replace("[51.001,35.0]", "[51.01,35.0]")))
        assertEquals(WalkingRouteResult.Failure(WalkingError.InvalidResponse), result(valid.replace("42.5", "-1")))
    }

    @Test fun propagatesCancellationAndMapsNetworkFailure() = runBlocking {
        val failure = OsrmWalkingProvider(FakeTransport { throw IOException() }, FakeClock())
        assertEquals(WalkingRouteResult.Failure(WalkingError.NetworkFailure), failure.route(source, target))
        val cancelled = OsrmWalkingProvider(FakeTransport { throw CancellationException("cancelled") }, FakeClock())
        assertTrue(runCatching { cancelled.route(source, target) }.exceptionOrNull() is CancellationException)
        assertEquals(WalkingMatrixResult.Failure(WalkingError.NetworkFailure), failure.matrix(listOf(source), listOf(target)))
        assertTrue(runCatching { cancelled.matrix(listOf(source), listOf(target)) }.exceptionOrNull() is CancellationException)
    }
}
