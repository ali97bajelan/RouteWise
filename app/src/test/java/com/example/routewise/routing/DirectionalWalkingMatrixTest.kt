package com.example.routewise.routing

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DirectionalWalkingMatrixTest {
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
