package com.example.routewise.routing

import java.util.PriorityQueue

/** A station and a specific directed service pattern, not a platform-independent station. */
data class MetroState(val stationId: String, val patternId: String)

data class ServicePattern(
    val id: String,
    val lineId: String,
    val direction: String,
    val stationIds: List<String>,
)

/** A null duration is unknown. Search costs are explicitly supplied and are not travel times. */
sealed class MetroEdge {
    abstract val from: MetroState
    abstract val to: MetroState
    abstract val durationSeconds: Int?
    abstract val searchCost: Int

    data class Ride(
        override val from: MetroState,
        override val to: MetroState,
        override val durationSeconds: Int?,
        override val searchCost: Int,
    ) : MetroEdge()

    data class Transfer(
        override val from: MetroState,
        override val to: MetroState,
        override val durationSeconds: Int?,
        override val searchCost: Int,
    ) : MetroEdge()
}

data class MetroPath(val edges: List<MetroEdge>) {
    val stops: Int get() = edges.count { it is MetroEdge.Ride }
    val transfers: Int get() = edges.count { it is MetroEdge.Transfer }
    val knownDurationSeconds: Long get() = edges.sumOf { (it.durationSeconds ?: 0).toLong() }
    val durationSeconds: Long? get() = if (edges.any { it.durationSeconds == null }) null else knownDurationSeconds
}

/** Directed graph. Transfers are explicit, including across station complexes. */
class MetroGraph(patterns: List<ServicePattern>, edges: List<MetroEdge>) {
    val patterns: Map<String, ServicePattern> = patterns.associateBy { it.id }
    val states: Set<MetroState>
    internal val outgoing: Map<MetroState, List<MetroEdge>>

    init {
        require(this.patterns.size == patterns.size) { "Duplicate service pattern ID" }
        patterns.forEach { pattern ->
            require(pattern.id.isNotBlank() && pattern.lineId.isNotBlank() && pattern.direction.isNotBlank())
            require(pattern.stationIds.size >= 2 && pattern.stationIds.all { it.isNotBlank() })
            require(pattern.stationIds.distinct().size == pattern.stationIds.size) { "Repeated station in service pattern" }
        }
        states = patterns.flatMap { pattern -> pattern.stationIds.map { MetroState(it, pattern.id) } }.toSet()
        require(edges.map { it.from to it.to }.distinct().size == edges.size) { "Duplicate directed edge" }
        edges.forEach { edge ->
            require(edge.from in states && edge.to in states) { "Unknown graph state" }
            require(edge.searchCost >= 0 && (edge.durationSeconds == null || edge.durationSeconds!! >= 0))
            when (edge) {
                is MetroEdge.Ride -> {
                    require(edge.from.patternId == edge.to.patternId)
                    val stations = this.patterns.getValue(edge.from.patternId).stationIds
                    val index = stations.indexOf(edge.from.stationId)
                    require(index >= 0 && index + 1 < stations.size && stations[index + 1] == edge.to.stationId) {
                        "Ride edges must follow consecutive directed stops"
                    }
                }
                is MetroEdge.Transfer -> require(edge.from.patternId != edge.to.patternId) {
                    "A transfer must change service pattern"
                }
            }
        }
        outgoing = edges.groupBy { it.from }.mapValues { (_, value) ->
            value.sortedWith(compareBy({ it.to.patternId }, { it.to.stationId }, { it.searchCost }))
        }
    }
}

/** Bounded uniform-cost enumeration of loopless state paths; no global-optimality claim if truncated. */
class MetroRouter(private val graph: MetroGraph) {
    data class Result(val paths: List<MetroPath>, val truncated: Boolean)
    private data class Candidate(val state: MetroState, val edges: List<MetroEdge>, val visited: Set<MetroState>, val cost: Long, val transfers: Int, val order: Long)

    fun route(originId: String, destinationId: String, limit: Int = 3, maxTransfers: Int = 3, maxExpansions: Int = 100_000): Result {
        require(limit > 0 && maxTransfers >= 0 && maxExpansions > 0)
        if (originId == destinationId) return Result(emptyList(), false)
        val queue = PriorityQueue(compareBy<Candidate>({ it.cost }, { it.order }))
        var order = 0L
        graph.states.filter { it.stationId == originId }.sortedBy { it.patternId }.forEach {
            queue.add(Candidate(it, emptyList(), setOf(it), 0, 0, order++))
        }
        val paths = mutableListOf<MetroPath>()
        var expansions = 0
        while (queue.isNotEmpty() && paths.size < limit && expansions < maxExpansions) {
            val candidate = queue.remove()
            expansions++
            if (candidate.state.stationId == destinationId && candidate.edges.any { it is MetroEdge.Ride }) {
                // Avoid journeys that finish with a transfer after the last ride.
                if (candidate.edges.last() is MetroEdge.Ride) paths += MetroPath(candidate.edges)
                continue
            }
            for (edge in graph.outgoing[candidate.state].orEmpty()) {
                // Starting with a transfer represents boarding that service directly.
                if (candidate.edges.isEmpty() && edge is MetroEdge.Transfer) continue
                if (edge.to in candidate.visited) continue
                if (edge is MetroEdge.Ride && candidate.visited.any { it.stationId == edge.to.stationId }) continue
                val transfers = candidate.transfers + if (edge is MetroEdge.Transfer) 1 else 0
                if (transfers > maxTransfers) continue
                // Consecutive transfers do not represent a valid change of vehicle.
                if (edge is MetroEdge.Transfer && candidate.edges.lastOrNull() is MetroEdge.Transfer) continue
                queue.add(Candidate(edge.to, candidate.edges + edge, candidate.visited + edge.to,
                    candidate.cost + edge.searchCost.toLong(), transfers, order++))
            }
        }
        return Result(paths, paths.size < limit && queue.isNotEmpty() && expansions >= maxExpansions)
    }
}
