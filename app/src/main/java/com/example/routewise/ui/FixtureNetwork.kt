package com.example.routewise.ui

import com.example.routewise.routing.AccessKey
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.JourneyPlanner
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.MetroState
import com.example.routewise.routing.PlanningSession
import com.example.routewise.routing.PlanningSessionBuilder
import com.example.routewise.routing.ServicePattern
import com.example.routewise.routing.StationSelector
import com.example.routewise.routing.TimingEvidence
import com.example.routewise.routing.TimingProvenance
import com.example.routewise.routing.WalkResult
import com.example.routewise.routing.WalkingLeg

/** Entirely fictional data for the visibly labeled demo; not a Tehran dataset. */
object FixtureNetwork {
    private val syntheticTiming = TimingProvenance(
        evidence = TimingEvidence.SYNTHETIC,
        explanation = "Fictional demo data; not observed or verified service.",
    )

    fun createSession(): PlanningSession {
        val stations = listOf("A", "B", "C", "X", "Y", "Z").mapIndexed { index, id ->
            CandidateStation(id, Coordinate(0.0, (index + 1) / 100.0))
        }
        fun state(station: String, pattern: String) = MetroState(station, pattern)
        fun ride(from: String, to: String, pattern: String, seconds: Int) =
            MetroEdge.Ride(state(from, pattern), state(to, pattern), seconds, seconds, syntheticTiming)
        val patterns = listOf(
            ServicePattern("L1", "L1", "X", listOf("A", "M", "X")),
            ServicePattern("L2", "L2", "Y", listOf("B", "Y")),
            ServicePattern("L3", "L3", "N", listOf("C", "N")),
            ServicePattern("L4", "L4", "Z", listOf("N", "Z")),
        )
        val edges = listOf(
            ride("A", "M", "L1", 90), ride("M", "X", "L1", 90),
            ride("B", "Y", "L2", 160), ride("C", "N", "L3", 85),
            MetroEdge.Transfer(state("N", "L3"), state("N", "L4"), 45, 45, syntheticTiming),
            ride("N", "Z", "L4", 85),
        )
        val router = MetroRouter(MetroGraph(patterns, edges))
        val origins = mapOf("A" to 120.0, "B" to 240.0, "C" to 180.0)
        val destinations = mapOf("X" to 300.0, "Y" to 120.0, "Z" to 60.0)
        fun walking(values: Map<String, Double>) = stations.associate { station ->
            val value = values[station.id]
            AccessKey(station.id, station.id) to if (value == null) WalkResult.NoRoute
            else WalkResult.Reachable(WalkingLeg(value, value * 1.1, syntheticTiming))
        }
        return PlanningSessionBuilder(StationSelector(), JourneyPlanner { from, to -> router.routeProfiles(from, to) })
            .build(Coordinate(0.0, 0.0), Coordinate(0.0, .07), stations, walking(origins), walking(destinations))
    }
}
