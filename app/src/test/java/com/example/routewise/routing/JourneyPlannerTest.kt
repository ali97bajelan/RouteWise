package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

/** Synthetic test points and timings do not represent Tehran stations or walks. */
class JourneyPlannerTest {
    private val zero = Coordinate(0.0, 0.0)
    private fun station(id: String, longitude: Double, vararg entrances: StationAccess) =
        CandidateStation(id, Coordinate(0.0, longitude), entrances.toList())
    private fun entrance(id: String, longitude: Double) = StationAccess(id, Coordinate(0.0, longitude), true)
    private fun key(station: String, access: String = station) = AccessKey(station, access)
    private fun walk(seconds: Double, meters: Double) = WalkResult.Reachable(WalkingLeg(seconds, meters))

    @Test fun haversineAndShortlistUsePhysicalStationsAndClosestEntrances() {
        assertEquals(0.0, haversineMeters(zero, zero), 0.001)
        assertEquals(111_195.0, haversineMeters(zero, Coordinate(0.0, 1.0)), 1.0)
        val selector = StationSelector(shortlistLimit = 2)
        val stations = listOf(station("far", 3.0), station("entrance", 4.0, entrance("door", .01)), station("near", .02))
        assertEquals(listOf("entrance", "near"), selector.shortlist(zero, stations).map { it.id })
        assertThrows(IllegalArgumentException::class.java) { selector.shortlist(zero, listOf(stations[0], stations[0])) }
        assertThrows(IllegalArgumentException::class.java) { Coordinate(Double.NaN, 0.0) }
    }

    @Test fun picksBestEntranceThenRanksStationsByWalkAndStableTies() {
        val stations = listOf(station("a", .01, entrance("east", .01), entrance("west", .02)), station("b", .02), station("c", .03), station("d", .04))
        val walks = mapOf(key("a", "east") to walk(8.0, 150.0), key("a", "west") to walk(6.0, 180.0), key("b") to walk(6.0, 100.0), key("c") to walk(6.0, 100.0), key("d") to walk(7.0, 20.0))
        val result = StationSelector().select(stations, walks)
        assertEquals(listOf("b", "c", "a"), result.selected.map { it.station.id })
        assertEquals("west", result.selected.last().access.id)
        assertFalse(result.selected.first().access.isEntrance)
        assertFalse(result.hasPartialCoverage)
    }

    @Test fun exposesFailuresMissingAndNoRouteSeparately() {
        val stations = listOf(station("a", .01, entrance("one", .01), entrance("two", .02)), station("b", .02), station("c", .03), station("d", .04))
        val result = StationSelector().select(stations, mapOf(key("a", "one") to walk(3.0, 10.0), key("a", "two") to WalkResult.ProviderFailure("timeout"), key("b") to WalkResult.NoRoute, key("c") to walk(4.0, 20.0)))
        assertEquals(listOf("a", "c"), result.selected.map { it.station.id })
        assertEquals(setOf(key("a", "two")), result.failedAccesses)
        assertEquals(setOf(key("b")), result.noRouteAccesses)
        assertEquals(setOf(key("d")), result.missingAccesses)
        assertTrue(result.hasPartialCoverage)
    }

    @Test fun independentDirectionalResultsChooseDifferentEntrances() {
        val stations = listOf(station("a", .01, entrance("west", .01), entrance("east", .02)))
        val selector = StationSelector()
        val access = selector.select(stations, mapOf(key("a", "west") to walk(10.0, 100.0), key("a", "east") to walk(20.0, 200.0)))
        val egress = selector.select(stations, mapOf(key("a", "west") to walk(30.0, 300.0), key("a", "east") to walk(5.0, 50.0)))
        assertEquals("west", access.selected.single().access.id)
        assertEquals("east", egress.selected.single().access.id)
    }

    @Test fun evaluatesAllNinePairsAndReusesWalkingResultsEvenWithoutMetroRoutes() {
        val selector = StationSelector()
        val origin = listOf(station("a", .01), station("b", .02), station("c", .03))
        val destination = listOf(station("a", .01), station("y", .04), station("z", .05))
        fun selected(stations: List<CandidateStation>) = selector.select(stations, stations.associate { key(it.id) to walk(10.0, 100.0) })
        val calls = mutableListOf<StationPair>()
        val plan = JourneyPlanner { from, to ->
            calls += StationPair(from, to)
            if (from == to || to == "z") MetroRouter.Result(emptyList(), false)
            else {
                val edge = MetroEdge.Ride(MetroState(from, "synthetic"), MetroState(to, "synthetic"), 50, 50)
                MetroRouter.Result(listOf(MetroPath(listOf(edge))), false)
            }
        }.plan(selected(origin), selected(destination))
        assertEquals(9, calls.size)
        assertEquals(9, calls.distinct().size)
        assertEquals(9, plan.pairs.size)
        assertEquals(5, plan.journeys.size)
        assertEquals(20.0, plan.journeys.first().walkingSeconds, 0.0)
        assertEquals(70.0, plan.journeys.first().knownDurationSeconds, 0.0)
        assertNull(plan.journeys.first().totalDurationSeconds)
    }

    @Test fun fewerCandidatesEvaluateOnlyAvailableCartesianProduct() {
        val selector = StationSelector()
        val origins = selector.select(listOf(station("a", .01)), mapOf(key("a") to walk(1.0, 1.0)))
        val destinations = selector.select(listOf(station("b", .02), station("c", .03)), mapOf(key("b") to walk(1.0, 1.0), key("c") to WalkResult.NoRoute))
        val plan = JourneyPlanner { _, _ -> MetroRouter.Result(emptyList(), true) }.plan(origins, destinations)
        assertEquals(listOf(StationPair("a", "b")), plan.pairs.map { it.pair })
        assertTrue(plan.pairs.single().result.truncated)
    }
}
