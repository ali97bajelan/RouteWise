package com.example.routewise.routing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val LOCATION_ROUTE_LIMIT = 10
internal const val LOCATION_CANDIDATE_LIMIT = 3
internal const val DEFAULT_TRANSFER_SECONDS = 4L * 60

/** Null means at least one ride lacks a timetable interval. */
internal fun estimateMetroDurationSeconds(
    path: MetroPath,
    rideDurationSeconds: (MetroEdge.Ride) -> Int? = { it.durationSeconds },
): Double? {
    var seconds = 0L
    for (edge in path.edges) {
        seconds += when (edge) {
            is MetroEdge.Ride -> (rideDurationSeconds(edge) ?: return null).toLong()
            is MetroEdge.Transfer -> DEFAULT_TRANSFER_SECONDS
        }
    }
    return seconds.toDouble()
}

internal data class LocationJourney(
    val pair: StationPair,
    val metro: MetroPath,
    val access: WalkingRouteResult?,
    val egress: WalkingRouteResult?,
    val metroSeconds: Double? = estimateMetroDurationSeconds(metro),
) {
    val metroStops = metro.stops
    val accessRoute get() = (access as? WalkingRouteResult.Success)?.route
    val egressRoute get() = (egress as? WalkingRouteResult.Success)?.route
    val walkingMeters: Double? =
        accessRoute?.let { start -> egressRoute?.let { end -> start.leg.distanceMeters + end.leg.distanceMeters } }
    val walkingSeconds: Double? =
        accessRoute?.let { start -> egressRoute?.let { end -> start.leg.durationSeconds + end.leg.durationSeconds } }
    val rankingSeconds: Double? = walkingSeconds?.let { walking -> metroSeconds?.plus(walking) }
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
    val updating: Boolean = false,
    // Keep an open itinerary current even if it drops out of the top ten.
    val allJourneys: List<LocationJourney> = journeys,
) {
    val hasUnconnectedCandidates: Boolean
        get() = connectedOrigins < originCandidates || connectedDestinations < destinationCandidates
}

internal enum class WalkingAvailability { MISSING_ENTRANCE, NO_ROUTE, TEMPORARILY_UNAVAILABLE, OTHER_FAILURE }

/** Reasons affecting the displayed options, after walking requests have finished. */
internal fun walkingAvailability(journeys: List<LocationJourney>): Set<WalkingAvailability> =
    journeys.flatMap { listOf(it.access, it.egress) }.mapNotNull { leg ->
        when (leg) {
            null -> WalkingAvailability.MISSING_ENTRANCE
            WalkingRouteResult.NoRoute -> WalkingAvailability.NO_ROUTE
            is WalkingRouteResult.Success -> null
            is WalkingRouteResult.Failure -> when (leg.error) {
                WalkingError.NetworkFailure, WalkingError.TimedOut, WalkingError.Unavailable,
                WalkingError.RateLimited -> WalkingAvailability.TEMPORARILY_UNAVAILABLE
                else -> WalkingAvailability.OTHER_FAILURE
            }
        }
    }.toSet()

/** Reorders the already selected options without fetching walking routes again. */
internal enum class LocationJourneyOrder { ESTIMATED_EFFORT, LEAST_WALKING, FEWEST_TRANSFERS, BALANCED }

private fun balancedLocationRanking(journeys: List<LocationJourney>): RankingResult.Available {
    val candidates = journeys.mapIndexedNotNull { index, journey ->
        val walking = journey.walkingSeconds ?: return@mapIndexedNotNull null
        val effort = journey.rankingSeconds ?: return@mapIndexedNotNull null
        RankingCandidate(index.toString(), effort, walking, journey.metro.transfers)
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
        ranked + journeys.filter { it.rankingSeconds == null }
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
        if (first.rankingSeconds == null) return LocationOrderExplanation.WALKING_UNAVAILABLE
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

internal fun CandidateStation.nearestEntrance(endpoint: Coordinate): StationAccess? =
    entrances.minWithOrNull(compareBy({ haversineMeters(endpoint, it.coordinate) }, { it.id }))

internal class LocationJourneyPlanner(
    private val walkingProvider: WalkingProvider,
    private val useMatrices: Boolean = false,
    private val metroDuration: (MetroPath) -> Double? = { estimateMetroDurationSeconds(it) },
    private val metroRoute: (String, String, Int) -> MetroRouter.Result,
) {
    private val selector = StationSelector(shortlistLimit = LOCATION_CANDIDATE_LIMIT)

    suspend fun plan(
        origin: Coordinate,
        destination: Coordinate,
        stations: List<CandidateStation>,
        originStationId: String? = null,
        destinationStationId: String? = null,
        onProgress: suspend (LocationJourneyPlan) -> Unit = {},
    ): LocationJourneyPlan = coroutineScope {
        val origins = originStationId?.let { id -> stations.filter { it.id == id } }
            ?: selector.shortlist(origin, stations)
        val destinations = destinationStationId?.let { id -> stations.filter { it.id == id } }
            ?: selector.shortlist(destination, stations)
        val candidates = origins.flatMap { from ->
            destinations.filter { it.id != from.id }.map { to -> StationPair(from.id, to.id) }
        }
        suspend fun evaluate(pair: StationPair): PairEvaluation {
            currentCoroutineContext().ensureActive()
            return PairEvaluation(pair, metroRoute(pair.originId, pair.destinationId, LOCATION_ROUTE_LIMIT))
        }

        val pairs = mutableListOf<PairEvaluation>()
        val access = mutableMapOf<String, WalkingRouteResult?>()
        val egress = mutableMapOf<String, WalkingRouteResult?>()
        suspend fun snapshot(updating: Boolean): LocationJourneyPlan {
            val connected = pairs.filter { it.result.paths.isNotEmpty() }
            val journeys = connected.filter { (pair) ->
                pair == connected.first().pair ||
                    (pair.originId in access && pair.destinationId in egress)
            }.flatMap { (pair, result) ->
                result.paths.map { path -> LocationJourney(pair, path, access[pair.originId], egress[pair.destinationId], metroDuration(path)) }
            }.distinctBy { journey ->
                journey.pair to journey.metro.edges.map { edge ->
                    ItinerarySegment(edge is MetroEdge.Transfer, edge.from, edge.to)
                }
            }.sortedWith(compareBy<LocationJourney>(
                { it.rankingSeconds == null },
                { it.rankingSeconds ?: Double.POSITIVE_INFINITY },
                { it.metroSeconds == null },
                { it.metroSeconds ?: Double.POSITIVE_INFINITY },
                { it.walkingSeconds ?: Double.POSITIVE_INFINITY },
                { it.walkingMeters ?: Double.POSITIVE_INFINITY },
                { it.metro.transfers },
                { it.pair.originId },
                { it.pair.destinationId },
            ))
            currentCoroutineContext().ensureActive()
            return LocationJourneyPlan(
                journeys = journeys.take(LOCATION_ROUTE_LIMIT),
                allJourneys = journeys,
                updating = updating,
                hasTruncatedMetroSearch = pairs.any { it.result.truncated },
                hasIncompleteWalking = (access.values + egress.values).any { it !is WalkingRouteResult.Success },
                originCandidates = origins.size,
                destinationCandidates = destinations.size,
                connectedOrigins = connected.map { it.pair.originId }.distinct().size,
                connectedDestinations = connected.map { it.pair.destinationId }.distinct().size,
                hasReducedShortlist = (originStationId == null && origins.size < LOCATION_CANDIDATE_LIMIT) ||
                    (destinationStationId == null && destinations.size < LOCATION_CANDIDATE_LIMIT),
            )
        }

        suspend fun resolve(station: CandidateStation, boarding: Boolean) {
            val legs = if (boarding) access else egress
            if (station.id in legs) return
            val endpoint = if (boarding) origin else destination
            val explicitId = if (boarding) originStationId else destinationStationId
            legs[station.id] = if (station.id == explicitId) {
                atStation(station.coordinate)
            } else {
                station.nearestEntrance(endpoint)?.let {
                    if (boarding) walk(endpoint, it.coordinate) else walk(it.coordinate, endpoint)
                }
            }
        }

        // Skip identical or disconnected stations before publishing the first usable pair.
        for (pair in candidates) {
            val evaluation = evaluate(pair)
            pairs += evaluation
            if (evaluation.result.paths.isNotEmpty()) break
        }
        val first = pairs.lastOrNull { it.result.paths.isNotEmpty() }?.pair
            ?: return@coroutineScope snapshot(false)
        val remaining = candidates.drop(pairs.size)
        val metro = async(Dispatchers.Default) { remaining.map { evaluate(it) } }
        onProgress(snapshot(true))
        if (useMatrices) {
            pairs += metro.await()
            val connected = pairs.filter { it.result.paths.isNotEmpty() }
            val starts = origins.filter { station -> connected.any { it.pair.originId == station.id } }
            val ends = destinations.filter { station -> connected.any { it.pair.destinationId == station.id } }
            val matrix = directionalWalkingMatrix(
                walkingProvider, origin, destination,
                origins.filter { it.id != originStationId },
                destinations.filter { it.id != destinationStationId },
            )
            fun matrixRoute(leg: MatrixWalkingLeg?): WalkingRouteResult? = when (val value = leg?.result) {
                null -> null
                WalkingEstimate.NoRoute -> WalkingRouteResult.NoRoute
                is WalkingEstimate.Failure -> WalkingRouteResult.Failure(value.error)
                is WalkingEstimate.Reachable -> {
                    val snap = value.snapAssessment
                    if (snap is SnapAssessment.Assessed &&
                        (snap.exceedsLimit || snap.sourceGapMeters > 75.0 || snap.targetGapMeters > 75.0)
                    ) WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded)
                    else WalkingRouteResult.Success(WalkingRoute(value.leg, emptyList(), isMatrixEstimate = true))
                }
            }
            starts.forEach { station ->
                access[station.id] = if (station.id == originStationId) atStation(station.coordinate)
                    else matrixRoute(matrix.access[station.id])
            }
            ends.forEach { station ->
                egress[station.id] = if (station.id == destinationStationId) atStation(station.coordinate)
                    else matrixRoute(matrix.egress[station.id])
            }
            return@coroutineScope snapshot(false)
        }
        resolve(origins.first { it.id == first.originId }, boarding = true)
        onProgress(snapshot(true))
        resolve(destinations.first { it.id == first.destinationId }, boarding = false)
        onProgress(snapshot(true))
        pairs += metro.await()

        val connected = pairs.filter { it.result.paths.isNotEmpty() }
        val starts = origins.filter { station -> connected.any { it.pair.originId == station.id } && station.id !in access }
        val ends = destinations.filter { station -> connected.any { it.pair.destinationId == station.id } && station.id !in egress }
        for (index in 0 until maxOf(starts.size, ends.size)) {
            starts.getOrNull(index)?.let {
                resolve(it, boarding = true)
                onProgress(snapshot(true))
            }
            ends.getOrNull(index)?.let {
                resolve(it, boarding = false)
                onProgress(snapshot(true))
            }
        }
        snapshot(false)
    }

    private fun atStation(coordinate: Coordinate): WalkingRouteResult =
        WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), listOf(coordinate)))

    private suspend fun walk(source: Coordinate, target: Coordinate): WalkingRouteResult {
        currentCoroutineContext().ensureActive()
        if (source == target) return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), emptyList()))
        val result = walkingProvider.route(source, target)
        currentCoroutineContext().ensureActive()
        return result
    }
}
