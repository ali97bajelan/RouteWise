package com.example.routewise.routing

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Matrix results retain the entrance and snap assessment so callers can distinguish an estimate
 * from a route with validated geometry.
 */
internal data class MatrixWalkingLeg(
    val entrance: StationAccess,
    val result: WalkingEstimate,
)

internal data class DirectionalWalkingMatrix(
    val access: Map<String, MatrixWalkingLeg>,
    val egress: Map<String, MatrixWalkingLeg>,
)

/** Requests at most one matrix in each direction. Stations without entrances are omitted. */
internal suspend fun directionalWalkingMatrix(
    provider: WalkingProvider,
    origin: Coordinate,
    destination: Coordinate,
    origins: List<CandidateStation>,
    destinations: List<CandidateStation>,
): DirectionalWalkingMatrix {
    suspend fun collect(stations: List<CandidateStation>, endpoint: Coordinate, boarding: Boolean): Map<String, MatrixWalkingLeg> {
        val accesses = stations.mapNotNull { station ->
            station.nearestEntrance(endpoint)?.let { station.id to it }
        }
        if (accesses.isEmpty()) return emptyMap()
        val sources = if (boarding) listOf(endpoint) else accesses.map { it.second.coordinate }
        val targets = if (boarding) accesses.map { it.second.coordinate } else listOf(endpoint)
        val matrix = provider.matrix(sources, targets)
        val rows = (matrix as? WalkingMatrixResult.Success)?.rows
        val valid = rows != null && rows.size == sources.size && rows.all { it.size == targets.size }
        return accesses.mapIndexed { index, (stationId, entrance) ->
            val result = if (valid) {
                if (boarding) rows!![0][index] else rows[index][0]
            } else {
                WalkingEstimate.Failure((matrix as? WalkingMatrixResult.Failure)?.error ?: WalkingError.InvalidResponse)
            }
            stationId to MatrixWalkingLeg(entrance, result)
        }.toMap()
    }
    return DirectionalWalkingMatrix(
        access = collect(origins, origin, boarding = true),
        egress = collect(destinations, destination, boarding = false),
    )
}

/**
 * Keeps the two most recent successful directional matrices briefly, so a search can await or
 * reuse the estimates requested when its endpoints were selected. Failed results are retried.
 */
internal class PrefetchedWalkingProvider(
    private val delegate: WalkingProvider,
    private val clock: ProviderClock = SystemProviderClock,
) : WalkingProvider by delegate {
    private data class Key(val sources: List<Coordinate>, val targets: List<Coordinate>)
    private data class Entry(val result: WalkingMatrixResult.Success, val expiresAt: Long)
    private val mutex = Mutex()
    private val entries = LinkedHashMap<Key, Entry>(2, 0.75f, true)

    override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult =
        mutex.withLock {
            val key = Key(sources.toList(), targets.toList())
            entries.entries.removeAll { it.value.expiresAt <= clock.nowMillis() }
            entries[key]?.let { return@withLock it.result }
            val result = delegate.matrix(key.sources, key.targets)
            currentCoroutineContext().ensureActive()
            if (result is WalkingMatrixResult.Success &&
                result.rows.size == key.sources.size &&
                result.rows.all { row -> row.size == key.targets.size && row.none { it is WalkingEstimate.Failure } }
            ) {
                entries[key] = Entry(result, clock.nowMillis() + 5 * 60_000L)
                while (entries.size > 2) entries.remove(entries.keys.first())
            }
            result
        }
}

internal data class WalkingEndpoints(val source: Coordinate, val target: Coordinate)

/** Fetch the distinct legs of at most three options, preserving direction. */
internal suspend fun loadWalkingDetails(
    provider: WalkingProvider,
    options: List<List<WalkingEndpoints>>,
): Map<WalkingEndpoints, WalkingRouteResult> {
    val results = linkedMapOf<WalkingEndpoints, WalkingRouteResult>()
    for (leg in options.take(3).flatten().distinct()) {
        results[leg] = if (leg.source == leg.target) {
            WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), listOf(leg.source)))
        } else {
            provider.route(leg.source, leg.target)
        }
    }
    return results
}
