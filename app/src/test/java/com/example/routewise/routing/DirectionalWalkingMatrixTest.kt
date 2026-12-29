package com.example.routewise.routing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class DirectionalWalkingMatrixTest {
    @Test fun concurrentRequestsSharePrefetchedMatrixAndPreserveDirection() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val entrance = Coordinate(35.001, 51.0)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val calls = mutableListOf<Pair<List<Coordinate>, List<Coordinate>>>()
        val delegate = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult = error("Unexpected route")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                calls += sources to targets
                if (calls.size == 1) { started.complete(Unit); release.await() }
                return WalkingMatrixResult.Success(sources.map { targets.map { WalkingEstimate.Reachable(WalkingLeg(1.0, 2.0)) } })
            }
        }
        val provider = PrefetchedWalkingProvider(delegate)
        val first = async(start = CoroutineStart.UNDISPATCHED) { provider.matrix(listOf(origin), listOf(entrance)) }
        started.await()
        val search = async(start = CoroutineStart.UNDISPATCHED) { provider.matrix(listOf(origin), listOf(entrance)) }
        assertEquals(1, calls.size)
        release.complete(Unit)
        assertEquals(first.await(), search.await())
        assertEquals(1, calls.size)
        provider.matrix(listOf(entrance), listOf(origin))
        assertEquals(2, calls.size)
    }

    @Test fun failedAndCancelledPrefetchesAreRetried() = runBlocking {
        val point = Coordinate(35.0, 51.0)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val delegate = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult = error("Unexpected route")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                calls++
                if (calls == 1) {
                    started.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                }
                if (calls == 2) return WalkingMatrixResult.Failure(WalkingError.RateLimited)
                return WalkingMatrixResult.Success(listOf(listOf(WalkingEstimate.Reachable(WalkingLeg(1.0, 2.0)))))
            }
        }
        val provider = PrefetchedWalkingProvider(delegate)
        val old = async(start = CoroutineStart.UNDISPATCHED) { provider.matrix(listOf(point), listOf(point)) }
        started.await()
        old.cancel()
        release.complete(Unit)
        old.join()
        assertTrue(old.isCancelled)
        assertEquals(WalkingMatrixResult.Failure(WalkingError.RateLimited), provider.matrix(listOf(point), listOf(point)))
        assertTrue(provider.matrix(listOf(point), listOf(point)) is WalkingMatrixResult.Success)
        assertTrue(provider.matrix(listOf(point), listOf(point)) is WalkingMatrixResult.Success)
        assertEquals(3, calls)
    }

    @Test fun detailRequestsReuseSharedLegsAndLimitOptions() = runBlocking {
        val a = Coordinate(35.0, 51.0)
        val b = Coordinate(35.01, 51.0)
        val c = Coordinate(35.02, 51.0)
        val d = Coordinate(35.03, 51.0)
        val shared = WalkingEndpoints(a, b)
        val reverse = WalkingEndpoints(b, a)
        val calls = mutableListOf<WalkingEndpoints>()
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls += WalkingEndpoints(source, target)
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(10.0, 10.0), listOf(source, target)))
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        loadWalkingDetails(provider, listOf(
            listOf(shared, WalkingEndpoints(b, c)),
            listOf(shared, reverse),
            listOf(WalkingEndpoints(c, c)),
            listOf(WalkingEndpoints(c, d)),
        ))
        assertEquals(listOf(shared, WalkingEndpoints(b, c), reverse), calls)
    }

    @Test fun batchesBothDirectionsAndPreservesStationOrder() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.1, 51.1)
        fun station(id: String, coordinate: Coordinate) =
            CandidateStation(id, coordinate, listOf(StationAccess(id, coordinate, true)))
        val starts = listOf(station("a", Coordinate(35.01, 51.0)), station("b", Coordinate(35.02, 51.0)))
        val ends = listOf(station("c", Coordinate(35.09, 51.1)), station("d", Coordinate(35.08, 51.1)))
        val calls = mutableListOf<Pair<List<Coordinate>, List<Coordinate>>>()
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Matrix collection must not request geometry")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                calls += sources to targets
                return WalkingMatrixResult.Success(sources.map { sourcesItem ->
                    targets.map { targetItem ->
                        WalkingEstimate.Reachable(WalkingLeg(haversineMeters(sourcesItem, targetItem), 10.0))
                    }
                })
            }
        }
        val result = directionalWalkingMatrix(provider, origin, destination, starts, ends)
        assertEquals(2, calls.size)
        assertEquals(listOf(origin) to starts.map { it.coordinate }, calls[0])
        assertEquals(ends.map { it.coordinate } to listOf(destination), calls[1])
        assertEquals(starts.map { it.id }, result.access.keys.toList())
        assertEquals(ends.map { it.id }, result.egress.keys.toList())
    }
}
