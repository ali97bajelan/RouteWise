package com.example.routewise.routing

import com.google.gson.annotations.SerializedName
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Coordinate(@field:SerializedName("latitude") val latitude: Double, @field:SerializedName("longitude") val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }
}

fun haversineMeters(a: Coordinate, b: Coordinate): Double {
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val deltaLat = lat2 - lat1
    val deltaLon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(deltaLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(deltaLon / 2).pow(2)
    return 2 * 6_371_000.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

data class StationAccess(val id: String, val coordinate: Coordinate, val isEntrance: Boolean)
data class CandidateStation(val id: String, val coordinate: Coordinate, val entrances: List<StationAccess> = emptyList()) {
    init {
        require(id.isNotBlank())
        require(entrances.all { it.id.isNotBlank() && it.isEntrance })
        require(entrances.map { it.id }.distinct().size == entrances.size)
    }

    fun accessPoints(): List<StationAccess> = entrances.ifEmpty { listOf(StationAccess(id, coordinate, false)) }
}

data class AccessKey(val stationId: String, val accessId: String)

data class WalkingLeg(
    val durationSeconds: Double,
    val distanceMeters: Double,
    val timingProvenance: TimingProvenance? = null,
) {
    init {
        require(durationSeconds.isFinite() && durationSeconds >= 0)
        require(distanceMeters.isFinite() && distanceMeters >= 0)
    }
}

sealed interface WalkResult {
    data class Reachable(val leg: WalkingLeg) : WalkResult
    data object NoRoute : WalkResult
    data class ProviderFailure(val message: String) : WalkResult
}

data class SelectedStation(val station: CandidateStation, val access: StationAccess, val walking: WalkingLeg)
data class SelectionResult(
    val selected: List<SelectedStation>,
    val shortlistSize: Int,
    val failedAccesses: Set<AccessKey>,
    val missingAccesses: Set<AccessKey>,
    val noRouteAccesses: Set<AccessKey>,
) {
    val hasPartialCoverage: Boolean get() = failedAccesses.isNotEmpty() || missingAccesses.isNotEmpty()
}

/** Selection is an approximation: actual walking times are evaluated only within the geographic shortlist. */
class StationSelector(private val shortlistLimit: Int = 10, private val candidateLimit: Int = 3) {
    init { require(shortlistLimit > 0 && candidateLimit > 0) }

    fun shortlist(endpoint: Coordinate, stations: List<CandidateStation>): List<CandidateStation> {
        require(stations.map { it.id }.distinct().size == stations.size) { "Station IDs must be unique" }
        return stations.sortedWith(compareBy<CandidateStation>({ station ->
            station.accessPoints().minOf { haversineMeters(endpoint, it.coordinate) }
        }, { it.id })).take(shortlistLimit)
    }

    /** Results must correspond to origin-to-entrance or exit-to-destination, as appropriate. */
    fun select(shortlist: List<CandidateStation>, walks: Map<AccessKey, WalkResult>): SelectionResult {
        require(shortlist.size <= shortlistLimit && shortlist.map { it.id }.distinct().size == shortlist.size)
        val failed = mutableSetOf<AccessKey>()
        val missing = mutableSetOf<AccessKey>()
        val noRoute = mutableSetOf<AccessKey>()
        val reachable = shortlist.mapNotNull { station ->
            val options = station.accessPoints().mapNotNull { access ->
                val key = AccessKey(station.id, access.id)
                when (val result = walks[key]) {
                    is WalkResult.Reachable -> SelectedStation(station, access, result.leg)
                    is WalkResult.ProviderFailure -> { failed += key; null }
                    WalkResult.NoRoute -> { noRoute += key; null }
                    null -> { missing += key; null }
                }
            }
            options.minWithOrNull(compareBy({ it.walking.durationSeconds }, { it.walking.distanceMeters }, { it.access.id }))
        }
        val selected = reachable.sortedWith(compareBy({ it.walking.durationSeconds }, { it.walking.distanceMeters }, { it.station.id })).take(candidateLimit)
        return SelectionResult(selected, shortlist.size, failed, missing, noRoute)
    }
}

data class StationPair(val originId: String, val destinationId: String)
data class PlannedMetroJourney(
    val access: SelectedStation,
    val metro: MetroPath,
    val egress: SelectedStation,
    val waits: WaitingTimes = WaitingTimes(),
) {
    val walkingSeconds: Double get() = access.walking.durationSeconds + egress.walking.durationSeconds
    val walkingMeters: Double get() = access.walking.distanceMeters + egress.walking.distanceMeters
    val timing: JourneyTiming get() = calculateJourneyTiming(this, waits)
    val knownDurationSeconds: Double get() = timing.knownSeconds
    val totalDurationSeconds: Double? get() = timing.totalSeconds
}
data class PairEvaluation(val pair: StationPair, val result: MetroRouter.Result)
data class JourneyPlan(val pairs: List<PairEvaluation>, val journeys: List<PlannedMetroJourney>)

/** Evaluates each selected pair exactly once and reuses its precomputed walking legs. */
class JourneyPlanner(private val metroRoute: (String, String) -> MetroRouter.Result) {
    fun plan(origins: SelectionResult, destinations: SelectionResult): JourneyPlan {
        val pairs = mutableListOf<PairEvaluation>()
        val journeys = mutableListOf<PlannedMetroJourney>()
        for (origin in origins.selected) for (destination in destinations.selected) {
            val pair = StationPair(origin.station.id, destination.station.id)
            val result = metroRoute(pair.originId, pair.destinationId)
            pairs += PairEvaluation(pair, result)
            for (path in result.paths) {
                if (pair.originId != pair.destinationId && path.stops > 0) {
                    journeys += PlannedMetroJourney(origin, path, destination)
                }
            }
        }
        return JourneyPlan(pairs, journeys)
    }
}
