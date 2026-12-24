package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

/** Fictional stations, coordinates, service patterns and durations. */
class PlanningSessionTest {
    private fun station(id: String, lon: Double) = CandidateStation(id, Coordinate(0.0, lon))
    private fun walk(seconds: Double) = WalkResult.Reachable(WalkingLeg(seconds, seconds * 2))
    private fun edge(from: String, to: String, pattern: String) =
        MetroEdge.Ride(MetroState(from, pattern), MetroState(to, pattern), 60, 60)

    @Test fun syntheticFlowSelectsEvaluatesAndReranksWithoutRepeatingSearch() {
        val stations = listOf(
            station("A", .01), station("B", .02), station("C", .03),
            station("X", .04), station("Y", .05), station("Z", .06),
        )
        val patterns = listOf(
            ServicePattern("p1", "l1", "fictional", listOf("A", "X")),
            ServicePattern("p2", "l2", "fictional", listOf("B", "Y")),
            ServicePattern("p3", "l3", "fictional", listOf("C", "Z")),
        )
        val router = MetroRouter(MetroGraph(patterns, listOf(edge("A", "X", "p1"), edge("B", "Y", "p2"), edge("C", "Z", "p3"))))
        var calls = 0
        val planner = JourneyPlanner { from, to ->
            calls++
            router.route(from, to, maxExpansions = if (from == "A" && to == "X") 1 else 100)
        }
        val originWalks = stations.associate { station ->
            AccessKey(station.id, station.id) to when (station.id) {
                "A" -> walk(10.0)
                "B" -> walk(20.0)
                "C" -> walk(30.0)
                "X" -> WalkResult.ProviderFailure("synthetic failure")
                else -> WalkResult.NoRoute
            }
        }
        val destinationWalks = stations.associate { station ->
            AccessKey(station.id, station.id) to when (station.id) {
                "X" -> walk(30.0)
                "Y" -> walk(20.0)
                "Z" -> walk(10.0)
                else -> WalkResult.NoRoute
            }
        }
        val session = PlanningSessionBuilder(StationSelector(), planner).build(
            Coordinate(0.0, 0.0), Coordinate(0.0, .07), stations, originWalks, destinationWalks,
        )
        assertEquals(9, calls)
        assertEquals(9, session.pairEvaluations.size)
        assertEquals(2, session.journeys.size)
        assertTrue(session.hasPartialWalkingCoverage)
        assertTrue(session.hasTruncatedMetroSearch)
        assertTrue(session.journeys.all { it.journey.totalDurationSeconds == null })
        assertEquals(RankingResult.TotalDurationUnavailable, session.rerank(RankingPreset.FASTEST).result)
        val balanced = session.rerank(RankingPreset.BALANCED)
        val ranked = balanced.result as RankingResult.Available
        assertEquals(2, ranked.candidates.size)
        assertEquals(setOf(RankingMetric.WALKING_DURATION, RankingMetric.TRANSFERS), ranked.comparedMetrics)
        assertTrue(ranked.candidates.all { balanced.journeys.containsKey(it.candidate.id) })
        session.rerank(RankingPreset.LEAST_WALKING)
        assertEquals(9, calls)
    }

    @Test fun duplicateItinerariesAreCollapsedAndIdsEscapeSeparators() {
        fun selection(id: String): SelectedStation {
            val station = station(id, 0.0)
            return SelectedStation(station, station.accessPoints().single(), WalkingLeg(1.0, 1.0))
        }
        val access = selection("A:1")
        val egress = selection("B")
        val path = MetroPath(listOf(edge("A:1", "B", "p")))
        val journey = PlannedMetroJourney(access, path, egress)
        val emptySelection = SelectionResult(emptyList(), 0, emptySet(), emptySet(), emptySet())
        val session = PlanningSession.fromPlan(emptySelection, emptySelection, JourneyPlan(emptyList(), listOf(journey, journey)))
        assertEquals(1, session.journeys.size)
        val conflicting = journey.copy(waits = WaitingTimes(initial = WaitDuration(5.0, TimingEvidence.SYNTHETIC, "fixture")))
        assertThrows(IllegalArgumentException::class.java) {
            PlanningSession.fromPlan(emptySelection, emptySelection, JourneyPlan(emptyList(), listOf(journey, conflicting)))
        }
        val other = itineraryIdentity(PlannedMetroJourney(selection("A"), MetroPath(listOf(edge("A", "1:B", "p"))), selection("1:B")))
        assertNotEquals(session.journeys.single().identity.stableId(), other.stableId())
    }
}
