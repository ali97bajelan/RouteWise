package com.example.routewise.routing

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationJourneyPlannerTest {
    @Test fun evaluatesNineNearestStationPairsAndSharesDirectionalWalkingLegs() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val starts = (1..4).map { CandidateStation("start$it", origin.copy(longitude = origin.longitude + it * 0.001)) }
        val ends = (1..4).map { CandidateStation("end$it", destination.copy(longitude = destination.longitude - it * 0.001)) }
        val requests = mutableListOf<Pair<Coordinate, Coordinate>>()
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                requests += source to target
                if (target == starts[2].coordinate) return WalkingRouteResult.Failure(WalkingError.TimedOut)
                val distance = when (target) {
                    starts[0].coordinate -> 100.0
                    starts[1].coordinate -> 300.0
                    else -> if (source == ends[0].coordinate) 200.0 else 50.0
                }
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(distance, distance), listOf(source, target)))
            }

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val metroRequests = mutableListOf<StationPair>()
        val planner = LocationJourneyPlanner(walkingProvider) { from, to ->
            val pair = StationPair(from, to)
            metroRequests += pair
            val paths = when (pair) {
                StationPair("start2", "end1") -> listOf(path(from, to, 1), path(from, to, 3))
                StationPair("start1", "end3") -> emptyList()
                else -> listOf(path(from, to, 2))
            }
            MetroRouter.Result(paths, truncated = pair == StationPair("start3", "end3"))
        }

        val result = planner.plan(origin, destination, (starts + ends).reversed())

        assertEquals(starts.take(3).flatMap { from -> ends.take(3).map { to -> StationPair(from.id, to.id) } }, metroRequests)
        assertEquals(starts.take(3).map { origin to it.coordinate } + ends.take(3).map { it.coordinate to destination }, requests)
        assertEquals(9, result.journeys.size)
        assertEquals(listOf(1, 2, 2, 2, 2, 2, 2, 2, 3), result.journeys.map { it.metroStops })
        assertEquals(500.0, result.journeys[0].walkingMeters)
        assertEquals(150.0, result.journeys[1].walkingMeters)
        assertNull(result.journeys[7].walkingMeters)
        assertSame(result.journeys.first().accessRoute, result.journeys.last().accessRoute)
        assertSame(result.journeys.first().egressRoute, result.journeys.last().egressRoute)
        assertTrue(result.hasIncompleteWalking)
        assertTrue(result.hasTruncatedMetroSearch)
    }

    @Test fun sharingTheNearestStationStillReturnsJourneysBetweenOtherStationPairs() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.0001)
        val shared = CandidateStation("shared", origin)
        val other = CandidateStation("other", origin.copy(longitude = 51.001))
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                assertTrue(source != target)
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(100.0, 100.0), listOf(source, target)))
            }

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { from, to ->
            assertTrue(from != to)
            MetroRouter.Result(listOf(path(from, to, 1)), truncated = false)
        }

        val result = planner.plan(origin, destination, listOf(shared, other))

        assertEquals(listOf(StationPair("shared", "other"), StationPair("other", "shared")), result.journeys.map { it.pair })
        assertEquals(100.0, result.journeys.first().walkingMeters)
    }

    private fun path(from: String, to: String, stops: Int): MetroPath {
        val ids = listOf(from) + (1 until stops).map { "intermediate$it" } + to
        return MetroPath(ids.zipWithNext { a, b ->
            MetroEdge.Ride(MetroState(a, "test"), MetroState(b, "test"), null, 1)
        })
    }
}
