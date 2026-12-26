package com.example.routewise.routing

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val LOCATION_ROUTE_LIMIT = 10
internal const val LOCATION_CANDIDATE_LIMIT = 3
internal const val MINUTES_PER_METRO_STOP = 2
internal const val MINUTES_PER_METRO_TRANSFER = 4 * MINUTES_PER_METRO_STOP

internal data class LocationJourney(
    val pair: StationPair,
    val metro: MetroPath,
    val access: WalkingRouteResult?,
    val egress: WalkingRouteResult?,
) {
    val metroStops = metro.stops
    val metroSeconds = (metroStops * MINUTES_PER_METRO_STOP + metro.transfers * MINUTES_PER_METRO_TRANSFER) * 60.0
    val accessRoute get() = (access as? WalkingRouteResult.Success)?.route
    val egressRoute get() = (egress as? WalkingRouteResult.Success)?.route
    val walkingMeters: Double? =
        accessRoute?.let { start -> egressRoute?.let { end -> start.leg.distanceMeters + end.leg.distanceMeters } }
    val walkingSeconds: Double? =
        accessRoute?.let { start -> egressRoute?.let { end -> start.leg.durationSeconds + end.leg.durationSeconds } }
    val rankingSeconds: Double? = walkingSeconds?.plus(metroSeconds)
}

internal data class LocationJourneyPlan(
    val journeys: List<LocationJourney>,
    val hasTruncatedMetroSearch: Boolean,
    val hasIncompleteWalking: Boolean,
    val originCandidates: Int,
    val destinationCandidates: Int,
    val connectedOrigins: Int,
    val connectedDestinations: Int,
    val hasReducedShortlist: Boolean,
) {
    val hasUnconnectedCandidates: Boolean
        get() = connectedOrigins < originCandidates || connectedDestinations < destinationCandidates
}

/** Reorders the already selected options without fetching walking routes again. */
internal enum class LocationJourneyOrder { ESTIMATED_EFFORT, LEAST_WALKING, FEWEST_TRANSFERS, BALANCED }

private fun balancedLocationRanking(journeys: List<LocationJourney>): RankingResult.Available {
    val candidates = journeys.mapIndexedNotNull { index, journey ->
        val walking = journey.walkingSeconds ?: return@mapIndexedNotNull null
        RankingCandidate(index.toString(), journey.rankingSeconds, walking, journey.metro.transfers)
    }
    return JourneyRanker().rank(candidates, RankingPreset.BALANCED) as RankingResult.Available
}

/** Normalized scores in input order; null means the walking estimate is incomplete. */
internal fun balancedLocationScores(journeys: List<LocationJourney>): List<Double?> {
    val scores = MutableList<Double?>(journeys.size) { null }
    balancedLocationRanking(journeys).candidates.forEach { ranked ->
        scores[ranked.candidate.id.toInt()] = ranked.score
    }
    return scores
}

internal fun orderLocationJourneys(
    journeys: List<LocationJourney>,
    order: LocationJourneyOrder,
): List<LocationJourney> = when (order) {
    LocationJourneyOrder.ESTIMATED_EFFORT -> journeys
    LocationJourneyOrder.LEAST_WALKING -> journeys.sortedWith(
        compareBy<LocationJourney>({ it.walkingSeconds == null }, { it.walkingSeconds ?: 0.0 }),
    )
    LocationJourneyOrder.FEWEST_TRANSFERS -> journeys.sortedBy { it.metro.transfers }
    LocationJourneyOrder.BALANCED -> {
        val ranked = balancedLocationRanking(journeys).candidates.map { journeys[it.candidate.id.toInt()] }
        ranked + journeys.filter { it.walkingSeconds == null }
    }
}

internal enum class LocationOrderExplanation { SINGLE_OPTION, LEADER, TIED_LEADER, WALKING_UNAVAILABLE }

/** Describes the first option in an already ordered, bounded result set. */
internal fun explainLocationOrder(
    journeys: List<LocationJourney>,
    order: LocationJourneyOrder,
): LocationOrderExplanation? {
    val first = journeys.firstOrNull() ?: return null
    if (journeys.size == 1) return LocationOrderExplanation.SINGLE_OPTION
    if (order == LocationJourneyOrder.BALANCED) {
        if (first.walkingSeconds == null) return LocationOrderExplanation.WALKING_UNAVAILABLE
        val ranked = balancedLocationRanking(journeys).candidates
        return if (ranked.drop(1).any { it.score == ranked.first().score }) {
            LocationOrderExplanation.TIED_LEADER
        } else LocationOrderExplanation.LEADER
    }
    val value: (LocationJourney) -> Double? = when (order) {
        LocationJourneyOrder.ESTIMATED_EFFORT -> { journey -> journey.rankingSeconds }
        LocationJourneyOrder.LEAST_WALKING -> { journey -> journey.walkingSeconds }
        LocationJourneyOrder.FEWEST_TRANSFERS -> { journey -> journey.metro.transfers.toDouble() }
        LocationJourneyOrder.BALANCED -> error("Balanced ordering is handled above")
    }
    val leaderValue = value(first) ?: return LocationOrderExplanation.WALKING_UNAVAILABLE
    return if (journeys.drop(1).any { value(it) == leaderValue }) {
        LocationOrderExplanation.TIED_LEADER
    } else {
        LocationOrderExplanation.LEADER
    }
}

internal class LocationJourneyPlanner(
    private val walkingProvider: WalkingProvider,
    private val metroRoute: (String, String, Int) -> MetroRouter.Result,
) {
    private val selector = StationSelector(shortlistLimit = LOCATION_CANDIDATE_LIMIT)

    suspend fun plan(
        origin: Coordinate,
        destination: Coordinate,
        stations: List<CandidateStation>,
        originStationId: String? = null,
        destinationStationId: String? = null,
    ): LocationJourneyPlan {
        val origins = originStationId?.let { id -> stations.filter { it.id == id } }
            ?: selector.shortlist(origin, stations)
        val destinations = destinationStationId?.let { id -> stations.filter { it.id == id } }
            ?: selector.shortlist(destination, stations)
        val pairs = buildList {
            for (from in origins) for (to in destinations) {
                currentCoroutineContext().ensureActive()
                if (from.id != to.id) {
                    val pair = StationPair(from.id, to.id)
                    // Every path in this pair shares its walking legs, so only its best paths can reach the overall limit.
                    add(PairEvaluation(pair, metroRoute(pair.originId, pair.destinationId, LOCATION_ROUTE_LIMIT)))
                }
            }
        }
        val connected = pairs.filter { it.result.paths.isNotEmpty() }
        val boardingIds = connected.mapTo(hashSetOf()) { it.pair.originId }
        val alightingIds = connected.mapTo(hashSetOf()) { it.pair.destinationId }
        val access = origins.filter { it.id in boardingIds }.associate { station ->
            station.id to if (station.id == originStationId) {
                atStation(station.coordinate)
            } else {
                station.nearestEntrance(origin)?.let { walk(origin, it.coordinate) }
            }
        }
        val egress = destinations.filter { it.id in alightingIds }.associate { station ->
            station.id to if (station.id == destinationStationId) {
                atStation(station.coordinate)
            } else {
                station.nearestEntrance(destination)?.let { walk(it.coordinate, destination) }
            }
        }

        val journeys = connected.flatMap { (pair, result) ->
            result.paths.map { path -> LocationJourney(pair, path, access.getValue(pair.originId), egress.getValue(pair.destinationId)) }
        }.distinctBy { journey ->
            journey.pair to journey.metro.edges.map { edge ->
                ItinerarySegment(edge is MetroEdge.Transfer, edge.from, edge.to)
            }
        }.sortedWith(compareBy<LocationJourney>(
            { it.rankingSeconds == null },
            { it.rankingSeconds ?: it.metroSeconds },
            { it.walkingSeconds ?: Double.POSITIVE_INFINITY },
            { it.walkingMeters ?: Double.POSITIVE_INFINITY },
            { it.metro.transfers },
            { it.pair.originId },
            { it.pair.destinationId },
        )).take(LOCATION_ROUTE_LIMIT)
        currentCoroutineContext().ensureActive()
        return LocationJourneyPlan(
            journeys = journeys,
            hasTruncatedMetroSearch = pairs.any { it.result.truncated },
            hasIncompleteWalking = (access.values + egress.values).any { it !is WalkingRouteResult.Success },
            originCandidates = origins.size,
            destinationCandidates = destinations.size,
            connectedOrigins = boardingIds.size,
            connectedDestinations = alightingIds.size,
            hasReducedShortlist = (originStationId == null && origins.size < LOCATION_CANDIDATE_LIMIT) ||
                (destinationStationId == null && destinations.size < LOCATION_CANDIDATE_LIMIT),
        )
    }

    private fun atStation(coordinate: Coordinate): WalkingRouteResult =
        WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), listOf(coordinate)))

    private fun CandidateStation.nearestEntrance(endpoint: Coordinate): StationAccess? =
        entrances.minWithOrNull(compareBy({ haversineMeters(endpoint, it.coordinate) }, { it.id }))

    private suspend fun walk(source: Coordinate, target: Coordinate): WalkingRouteResult {
        currentCoroutineContext().ensureActive()
        if (source == target) return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), emptyList()))
        val result = walkingProvider.route(source, target)
        currentCoroutineContext().ensureActive()
        return result
    }
}
