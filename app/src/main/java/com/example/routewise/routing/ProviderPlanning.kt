package com.example.routewise.routing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class ProviderPlanningLimits(
    val maxFallbackRequestsPerMatrix: Int,
    val maxSnapValidationRequests: Int,
    val maxEndpointSnapGapMeters: Double,
) {
    init {
        require(maxFallbackRequestsPerMatrix > 0 && maxSnapValidationRequests >= 0)
        require(maxEndpointSnapGapMeters.isFinite() && maxEndpointSnapGapMeters >= 0)
    }
}

data class DirectionalWalkingResults(
    val originShortlist: List<CandidateStation>,
    val destinationShortlist: List<CandidateStation>,
    val originWalks: Map<AccessKey, WalkResult>,
    val destinationWalks: Map<AccessKey, WalkResult>,
)

/**
 * Builds directional access inputs. Origins are sources to station entrances; station exits are
 * sources to the destination. A matrix cell without endpoint snap evidence is checked with a route
 * geometry request before it can participate in station selection.
 */
suspend fun collectDirectionalWalkingResults(
    provider: WalkingProvider,
    selector: StationSelector,
    origin: Coordinate,
    destination: Coordinate,
    stations: List<CandidateStation>,
    limits: ProviderPlanningLimits,
): DirectionalWalkingResults {
    val originShortlist = selector.shortlist(origin, stations)
    val destinationShortlist = selector.shortlist(destination, stations)
    var validations = 0

    suspend fun collect(
        sources: List<Coordinate>,
        targets: List<Coordinate>,
        keys: List<AccessKey>,
    ): Map<AccessKey, WalkResult> {
        if (keys.isEmpty()) return emptyMap()
        val matrix = walkingMatrix(provider, sources, targets, limits.maxFallbackRequestsPerMatrix)
        if (matrix is WalkingMatrixResult.Failure) {
            return keys.associateWith { WalkResult.ProviderFailure(matrix.error.name) }
        }
        matrix as WalkingMatrixResult.Success
        if (matrix.rows.size != sources.size || matrix.rows.any { it.size != targets.size }) {
            return keys.associateWith { WalkResult.ProviderFailure(WalkingError.InvalidResponse.name) }
        }

        val results = linkedMapOf<AccessKey, WalkResult>()
        for (sourceIndex in sources.indices) {
            for (targetIndex in targets.indices) {
                val key = keys[sourceIndex * targets.size + targetIndex]
                val estimate = matrix.rows[sourceIndex][targetIndex]
                results[key] = when (estimate) {
                    WalkingEstimate.NoRoute -> WalkResult.NoRoute
                    is WalkingEstimate.Failure -> WalkResult.ProviderFailure(estimate.error.name)
                    is WalkingEstimate.Reachable -> {
                        when (val snap = estimate.snapAssessment) {
                            is SnapAssessment.Assessed -> {
                                val exceedsPolicy = snap.exceedsLimit ||
                                    snap.sourceGapMeters > limits.maxEndpointSnapGapMeters ||
                                    snap.targetGapMeters > limits.maxEndpointSnapGapMeters
                                if (exceedsPolicy) WalkResult.ProviderFailure(WalkingError.SnapLimitExceeded.name)
                                else WalkResult.Reachable(estimate.leg)
                            }
                            SnapAssessment.MissingGeometry -> WalkResult.ProviderFailure(WalkingError.SnapEvidenceMissing.name)
                            null -> {
                                if (validations >= limits.maxSnapValidationRequests) {
                                    WalkResult.ProviderFailure(WalkingError.SnapValidationLimitExceeded.name)
                                } else {
                                    validations++
                                    when (val route = provider.route(sources[sourceIndex], targets[targetIndex])) {
                                        WalkingRouteResult.NoRoute -> WalkResult.NoRoute
                                        is WalkingRouteResult.Failure -> WalkResult.ProviderFailure(route.error.name)
                                        is WalkingRouteResult.Success -> {
                                            when (val routeSnap = assessRouteSnap(
                                                sources[sourceIndex],
                                                targets[targetIndex],
                                                route.route.geometry,
                                                limits.maxEndpointSnapGapMeters,
                                            )) {
                                                SnapAssessment.MissingGeometry ->
                                                    WalkResult.ProviderFailure(WalkingError.SnapEvidenceMissing.name)
                                                is SnapAssessment.Assessed ->
                                                    if (routeSnap.exceedsLimit) WalkResult.ProviderFailure(WalkingError.SnapLimitExceeded.name)
                                                    else WalkResult.Reachable(route.route.leg)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return results
    }

    val originAccesses = originShortlist.flatMap { station -> station.accessPoints().map { station to it } }
    val destinationAccesses = destinationShortlist.flatMap { station -> station.accessPoints().map { station to it } }
    val originKeys = originAccesses.map { (station, access) -> AccessKey(station.id, access.id) }
    val destinationKeys = destinationAccesses.map { (station, access) -> AccessKey(station.id, access.id) }
    val originMatrix = collect(
        sources = listOf(origin),
        targets = originAccesses.map { it.second.coordinate },
        keys = originKeys,
    )
    val destinationMatrix = collect(
        sources = destinationAccesses.map { it.second.coordinate },
        targets = listOf(destination),
        keys = destinationKeys,
    )
    return DirectionalWalkingResults(originShortlist, destinationShortlist, originMatrix, destinationMatrix)
}

/** A monotonically versioned request gate. Only the newest successful result can be committed. */
sealed interface LatestRequestResult<out T> {
    data class Current<T>(val value: T) : LatestRequestResult<T>
    data object Superseded : LatestRequestResult<Nothing>
}

class LatestRequestRunner {
    private val lock = Any()
    private var generation = 0L
    private var activeJob: Job? = null

    suspend fun <T> runLatest(block: suspend () -> T): LatestRequestResult<T> = coroutineScope {
        val work = async(start = CoroutineStart.LAZY) { block() }
        val token = synchronized(lock) {
            generation += 1
            activeJob?.cancel(CancellationException("Replaced by a newer routing search"))
            activeJob = work
            generation
        }
        work.start()
        try {
            val value = work.await()
            synchronized(lock) {
                if (token == generation) LatestRequestResult.Current(value) else LatestRequestResult.Superseded
            }
        } catch (cancelled: CancellationException) {
            val replaced = synchronized(lock) { token != generation }
            if (replaced) LatestRequestResult.Superseded else throw cancelled
        } finally {
            synchronized(lock) {
                if (token == generation && activeJob === work) activeJob = null
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            generation += 1
            activeJob?.cancel(CancellationException("Routing search cancelled by user"))
            activeJob = null
        }
    }
}

/** Provider-backed session builder that exposes only the latest request result to the caller. */
class ProviderPlanningCoordinator(
    private val provider: WalkingProvider,
    private val selector: StationSelector,
    private val planner: JourneyPlanner,
    private val limits: ProviderPlanningLimits,
) {
    private val latest = LatestRequestRunner()

    suspend fun planLatest(
        origin: Coordinate,
        destination: Coordinate,
        stations: List<CandidateStation>,
    ): LatestRequestResult<PlanningSession> = latest.runLatest {
        val walks = collectDirectionalWalkingResults(provider, selector, origin, destination, stations, limits)
        PlanningSessionBuilder(selector, planner).build(
            origin = origin,
            destination = destination,
            stations = stations,
            originWalks = walks.originWalks,
            destinationWalks = walks.destinationWalks,
        )
    }

    fun cancel() = latest.cancel()
}
