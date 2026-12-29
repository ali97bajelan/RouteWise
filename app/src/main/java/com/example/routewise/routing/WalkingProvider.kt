package com.example.routewise.routing

/** Errors are distinct from a confirmed absence of a route. Cancellation must propagate. */
enum class WalkingError {
    Unsupported,
    RateLimited,
    Unavailable,
    NetworkFailure,
    TimedOut,
    InvalidRequest,
    InvalidResponse,
    ResponseTooLarge,
    FallbackLimitExceeded,
    SnapEvidenceMissing,
    SnapLimitExceeded,
    SnapValidationLimitExceeded,
    Unauthorized,
}

sealed interface WalkingEstimate {
    data class Reachable(
        val leg: WalkingLeg,
        /** Null means the matrix did not expose its correlated endpoints; validate with a route call. */
        val snapAssessment: SnapAssessment? = null,
    ) : WalkingEstimate
    data object NoRoute : WalkingEstimate
    data class Failure(val error: WalkingError) : WalkingEstimate
}

data class WalkingRoute(val leg: WalkingLeg, val geometry: List<Coordinate>, val isMatrixEstimate: Boolean = false)

sealed interface WalkingRouteResult {
    data class Success(val route: WalkingRoute) : WalkingRouteResult
    data object NoRoute : WalkingRouteResult
    data class Failure(val error: WalkingError) : WalkingRouteResult
}

/** Rows correspond to sources and columns to targets, in request order. */
sealed interface WalkingMatrixResult {
    data class Success(val rows: List<List<WalkingEstimate>>) : WalkingMatrixResult
    data class Failure(val error: WalkingError) : WalkingMatrixResult
}

/** Implementations must preserve the requested direction. */
interface WalkingProvider {
    suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult
    suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult
}

/** Fallback is limited to providers that explicitly do not support matrices. */
suspend fun walkingMatrix(
    provider: WalkingProvider,
    sources: List<Coordinate>,
    targets: List<Coordinate>,
    maxFallbackRequests: Int,
): WalkingMatrixResult {
    require(sources.isNotEmpty() && targets.isNotEmpty() && maxFallbackRequests > 0)
    return when (val result = provider.matrix(sources, targets)) {
        is WalkingMatrixResult.Success -> {
            if (result.rows.size != sources.size || result.rows.any { it.size != targets.size }) {
                WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
            } else result
        }
        is WalkingMatrixResult.Failure -> {
            if (result.error != WalkingError.Unsupported) return result
            if (sources.size.toLong() * targets.size > maxFallbackRequests) {
                return WalkingMatrixResult.Failure(WalkingError.FallbackLimitExceeded)
            }
            val rows = mutableListOf<List<WalkingEstimate>>()
            for (source in sources) {
                val row = mutableListOf<WalkingEstimate>()
                for (target in targets) {
                    row += when (val route = provider.route(source, target)) {
                        // Preserve measured gaps; the planning caller applies its own snap limit.
                        is WalkingRouteResult.Success -> WalkingEstimate.Reachable(
                            route.route.leg,
                            assessRouteSnap(source, target, route.route.geometry, Double.MAX_VALUE),
                        )
                        WalkingRouteResult.NoRoute -> WalkingEstimate.NoRoute
                        is WalkingRouteResult.Failure -> {
                            if (route.error in setOf(
                                    WalkingError.RateLimited,
                                    WalkingError.Unauthorized,
                                    WalkingError.Unavailable,
                                    WalkingError.NetworkFailure,
                                    WalkingError.TimedOut,
                                )
                            ) return WalkingMatrixResult.Failure(route.error)
                            WalkingEstimate.Failure(route.error)
                        }
                    }
                }
                rows += row
            }
            WalkingMatrixResult.Success(rows)
        }
    }
}

sealed interface SnapAssessment {
    data object MissingGeometry : SnapAssessment
    data class Assessed(val sourceGapMeters: Double, val targetGapMeters: Double, val exceedsLimit: Boolean) : SnapAssessment
}

/** A proximity check alone does not verify access or establish a walkable connector. */
fun assessRouteSnap(source: Coordinate, target: Coordinate, geometry: List<Coordinate>, maxGapMeters: Double): SnapAssessment {
    require(maxGapMeters.isFinite() && maxGapMeters >= 0)
    if (geometry.size < 2) return SnapAssessment.MissingGeometry
    val sourceGap = haversineMeters(source, geometry.first())
    val targetGap = haversineMeters(target, geometry.last())
    return SnapAssessment.Assessed(sourceGap, targetGap, sourceGap > maxGapMeters || targetGap > maxGapMeters)
}
