package com.example.routewise.routing

/** A service sequence describes boardings, alightings and explicit transfer connections. */
data class ItinerarySegment(
    val isTransfer: Boolean,
    val from: MetroState,
    val to: MetroState,
)

data class ItineraryIdentity(
    val originStationId: String,
    val destinationStationId: String,
    val segments: List<ItinerarySegment>,
) {
    /** Length-prefix fields so station and pattern IDs cannot create delimiter collisions. */
    fun stableId(): String {
        val fields = mutableListOf(originStationId, destinationStationId)
        for (segment in segments) {
            fields += if (segment.isTransfer) "transfer" else "ride"
            fields += segment.from.stationId
            fields += segment.from.patternId
            fields += segment.to.stationId
            fields += segment.to.patternId
        }
        return fields.joinToString("") { "${it.length}:$it" }
    }
}

fun itineraryIdentity(journey: PlannedMetroJourney): ItineraryIdentity {
    val segments = mutableListOf<ItinerarySegment>()
    for (edge in journey.metro.edges) {
        when (edge) {
            is MetroEdge.Ride -> {
                val previous = segments.lastOrNull()
                if (previous != null && !previous.isTransfer && previous.to == edge.from) {
                    segments[segments.lastIndex] = previous.copy(to = edge.to)
                } else {
                    segments += ItinerarySegment(false, edge.from, edge.to)
                }
            }
            is MetroEdge.Transfer -> segments += ItinerarySegment(true, edge.from, edge.to)
        }
    }
    return ItineraryIdentity(journey.access.station.id, journey.egress.station.id, segments)
}

data class SessionJourney(val identity: ItineraryIdentity, val journey: PlannedMetroJourney)
data class SessionRanking(val result: RankingResult, val journeys: Map<String, PlannedMetroJourney>)

/** A cached, deduplicated result. Preference changes never call the metro or walking provider. */
class PlanningSession private constructor(
    val originSelection: SelectionResult,
    val destinationSelection: SelectionResult,
    val pairEvaluations: List<PairEvaluation>,
    val journeys: List<SessionJourney>,
) {
    val hasPartialWalkingCoverage: Boolean
        get() = originSelection.hasPartialCoverage || destinationSelection.hasPartialCoverage
    val hasTruncatedMetroSearch: Boolean get() = pairEvaluations.any { it.result.truncated }

    fun rerank(preset: RankingPreset, weights: RankingWeights = RankingWeights()): SessionRanking {
        val byId = journeys.associate { it.identity.stableId() to it.journey }
        val candidates = byId.map { (id, journey) -> RankingCandidate.fromJourney(id, journey) }
        return SessionRanking(JourneyRanker(weights).rank(candidates, preset), byId)
    }

    companion object {
        fun fromPlan(origins: SelectionResult, destinations: SelectionResult, plan: JourneyPlan): PlanningSession {
            val distinct = linkedMapOf<ItineraryIdentity, PlannedMetroJourney>()
            for (journey in plan.journeys) {
                val identity = itineraryIdentity(journey)
                val previous = distinct.putIfAbsent(identity, journey)
                require(previous == null || previous == journey) {
                    "Duplicate itinerary has conflicting journey details"
                }
            }
            return PlanningSession(origins, destinations, plan.pairs,
                distinct.map { (identity, journey) -> SessionJourney(identity, journey) })
        }
    }
}

/** The caller supplies directional walking outcomes; this class does not perform network requests. */
class PlanningSessionBuilder(
    private val selector: StationSelector,
    private val planner: JourneyPlanner,
) {
    fun build(
        origin: Coordinate,
        destination: Coordinate,
        stations: List<CandidateStation>,
        originWalks: Map<AccessKey, WalkResult>,
        destinationWalks: Map<AccessKey, WalkResult>,
    ): PlanningSession {
        val originSelection = selector.select(selector.shortlist(origin, stations), originWalks)
        val destinationSelection = selector.select(selector.shortlist(destination, stations), destinationWalks)
        val plan = planner.plan(originSelection, destinationSelection)
        return PlanningSession.fromPlan(originSelection, destinationSelection, plan)
    }
}
