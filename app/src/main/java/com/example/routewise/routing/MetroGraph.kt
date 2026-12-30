package com.example.routewise.routing

import java.util.PriorityQueue
import java.util.concurrent.ConcurrentHashMap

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
        val timingProvenance: TimingProvenance? = null,
    ) : MetroEdge()

    data class Transfer(
        override val from: MetroState,
        override val to: MetroState,
        override val durationSeconds: Int?,
        override val searchCost: Int,
        val timingProvenance: TimingProvenance? = null,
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

/** Searches directed metro services while respecting the stations visited by each path. */
class MetroRouter(
    private val graph: MetroGraph,
    private val rideDurationSeconds: (MetroEdge.Ride) -> Int? = { it.durationSeconds },
) {
    internal fun estimatedDurationSeconds(path: MetroPath): Double? =
        estimateMetroDurationSeconds(path, rideDurationSeconds)

    data class Result(val paths: List<MetroPath>, val truncated: Boolean)
    private enum class Profile { SEARCH_COST, FEWEST_TRANSFERS, KNOWN_DURATION }
    private data class Cost(val primary: Long, val secondary: Long) : Comparable<Cost> {
        override fun compareTo(other: Cost): Int =
            compareValuesBy(this, other, Cost::primary, Cost::secondary)

        operator fun plus(other: Cost): Cost = Cost(primary + other.primary, secondary + other.secondary)
    }
    private data class Label(
        val state: MetroState,
        val visited: Set<MetroState>,
        val transfers: Int,
        val lastWasTransfer: Boolean,
    )
    private data class Candidate(val start: MetroState, val edges: List<MetroEdge>, val label: Label, val cost: Cost, val order: Long)
    private class Budget(var remaining: Int, var truncated: Boolean = false)
    private data class MetroBound(val state: MetroState, val cost: Cost)
    private data class RankedPrefix(
        val state: MetroState,
        val visited: Set<MetroState>,
        val edges: List<MetroEdge>,
        val cost: Cost,
        val lowerBound: Cost,
        val order: Long,
    )

    private val incoming by lazy { graph.outgoing.values.flatten().groupBy { it.to } }
    private val rankingBounds = ConcurrentHashMap<String, Map<MetroState, Cost>>()

    fun route(originId: String, destinationId: String, limit: Int = 3, maxTransfers: Int = 3, maxExpansions: Int = 100_000): Result =
        search(originId, destinationId, limit, maxTransfers, maxExpansions, Profile.SEARCH_COST)

    /** The duration profile uses only known edge times, not waits or total journey time. */
    fun routeProfiles(originId: String, destinationId: String, limitPerProfile: Int = 3,
        maxTransfers: Int = 3, maxExpansions: Int = 100_000): Result {
        val results = Profile.entries.map { profile ->
            search(originId, destinationId, limitPerProfile, maxTransfers, maxExpansions, profile)
        }
        return Result(results.flatMap { it.paths }.distinctBy { it.edges }, results.any { it.truncated })
    }

    /** Returns the best metro paths by weighted cost, using a reverse shortest-path bound for A*. */
    internal fun rankedRoutes(
        originId: String,
        destinationId: String,
        limit: Int,
        maxExpansions: Int = 100_000,
    ): Result {
        require(limit > 0 && maxExpansions > 0)
        if (originId == destinationId) return Result(emptyList(), false)

        val bounds = rankingBounds.computeIfAbsent(destinationId, ::remainingRankingCosts)
        val frontier = PriorityQueue(compareBy<RankedPrefix>({ it.lowerBound }, { it.order }))
        var order = 0L
        for (state in graph.states.filter { it.stationId == originId }.sortedBy { it.patternId }) {
            val remaining = bounds[state] ?: continue
            frontier.add(RankedPrefix(state, setOf(state), emptyList(), Cost(0, 0), remaining, order++))
        }

        val paths = mutableListOf<MetroPath>()
        var expansions = 0
        while (frontier.isNotEmpty() && paths.size < limit) {
            if (expansions == maxExpansions) return Result(paths, truncated = true)
            expansions++
            val current = frontier.remove()
            val lastEdge = current.edges.lastOrNull()
            if (current.state.stationId == destinationId) {
                if (lastEdge is MetroEdge.Ride) paths += MetroPath(current.edges)
                continue
            }
            for (edge in graph.outgoing[current.state].orEmpty()) {
                val remaining = bounds[edge.to] ?: continue
                if (!canTraverse(edge, current.visited, lastEdge, canTransfer = true)) continue
                val cost = current.cost + rankingCost(edge)
                frontier.add(RankedPrefix(edge.to, current.visited + edge.to, current.edges + edge, cost, cost + remaining, order++))
            }
        }
        return Result(paths, truncated = false)
    }

    // Relaxing the boarding and visited-station rules gives a lower bound for each path prefix.
    private fun remainingRankingCosts(destinationId: String): Map<MetroState, Cost> {
        val queue = PriorityQueue(compareBy(MetroBound::cost))
        val costs = mutableMapOf<MetroState, Cost>()
        val zero = Cost(0, 0)
        for (state in graph.states.filter { it.stationId == destinationId }) {
            costs[state] = zero
            queue.add(MetroBound(state, zero))
        }
        while (queue.isNotEmpty()) {
            val current = queue.remove()
            if (costs[current.state] != current.cost) continue
            for (edge in incoming[current.state].orEmpty()) {
                val candidate = current.cost + rankingCost(edge)
                val previous = costs[edge.from]
                if (previous == null || candidate < previous) {
                    costs[edge.from] = candidate
                    queue.add(MetroBound(edge.from, candidate))
                }
            }
        }
        return costs
    }

    // Prefer complete estimates; unknown intervals are never treated as a travel time.
    private fun rankingCost(edge: MetroEdge): Cost = when (edge) {
        is MetroEdge.Ride -> rideDurationSeconds(edge)?.let { Cost(0, it.toLong()) } ?: Cost(1, 0)
        is MetroEdge.Transfer -> Cost(0, DEFAULT_TRANSFER_SECONDS)
    }

    /** Enumerates simple passenger paths within the expansion budget. */
    fun allRoutes(
        originId: String,
        destinationId: String,
        maxExpansions: Int = 100_000,
    ): Result {
        require(maxExpansions > 0)
        if (originId == destinationId) return Result(emptyList(), false)

        val paths = mutableListOf<MetroPath>()
        val edges = mutableListOf<MetroEdge>()
        val visited = hashSetOf<MetroState>()
        val budget = Budget(maxExpansions)

        fun visit(state: MetroState) {
            if (budget.remaining == 0) {
                budget.truncated = true
                return
            }
            budget.remaining--
            val lastEdge = edges.lastOrNull()
            if (state.stationId == destinationId) {
                if (lastEdge is MetroEdge.Ride) paths += MetroPath(edges.toList())
                return
            }
            for (edge in graph.outgoing[state].orEmpty()) {
                if (!canTraverse(edge, visited, lastEdge, canTransfer = true)) continue
                edges += edge
                visited += edge.to
                visit(edge.to)
                visited.remove(edge.to)
                edges.removeAt(edges.lastIndex)
                if (budget.truncated) return
            }
        }

        for (start in graph.states.filter { it.stationId == originId }.sortedBy { it.patternId }) {
            visited += start
            visit(start)
            visited.remove(start)
            if (budget.truncated) break
        }
        return Result(paths, budget.truncated)
    }

    private fun canTraverse(
        edge: MetroEdge,
        visited: Set<MetroState>,
        lastEdge: MetroEdge?,
        canTransfer: Boolean,
    ): Boolean {
        if (edge.to in visited) return false
        return when (edge) {
            is MetroEdge.Ride -> visited.none { it.stationId == edge.to.stationId }
            is MetroEdge.Transfer -> canTransfer && lastEdge is MetroEdge.Ride
        }
    }

    private fun search(originId: String, destinationId: String, limit: Int, maxTransfers: Int,
        maxExpansions: Int, profile: Profile): Result {
        require(limit > 0 && maxTransfers >= 0 && maxExpansions > 0)
        if (originId == destinationId) return Result(emptyList(), false)
        val budget = Budget(maxExpansions)
        var order = 0L
        val comparator = compareBy<Candidate>({ it.cost }, { it.order })
        val alternatives = PriorityQueue(comparator)
        val queued = mutableSetOf<List<MetroEdge>>()
        val accepted = mutableListOf<Candidate>()

        fun stepCost(edge: MetroEdge): Cost = when (profile) {
            Profile.SEARCH_COST -> Cost(edge.searchCost.toLong(), 0)
            Profile.FEWEST_TRANSFERS -> Cost(if (edge is MetroEdge.Transfer) 1 else 0, edge.searchCost.toLong())
            Profile.KNOWN_DURATION -> Cost(requireNotNull(edge.durationSeconds).toLong(), 0)
        }
        fun initial(start: MetroState) = Candidate(start, emptyList(), Label(start, setOf(start), 0, false), Cost(0, 0), order++)
        fun extend(candidate: Candidate, edge: MetroEdge): Candidate {
            val label = candidate.label
            return Candidate(candidate.start, candidate.edges + edge,
                Label(edge.to, label.visited + edge.to, label.transfers + if (edge is MetroEdge.Transfer) 1 else 0,
                    edge is MetroEdge.Transfer), candidate.cost + stepCost(edge), order++)
        }
        fun shortest(root: Candidate, banned: Set<MetroEdge>): Candidate? {
            val queue = PriorityQueue(comparator)
            val best = mutableMapOf(root.label to root.cost)
            queue.add(root)
            while (queue.isNotEmpty()) {
                if (budget.remaining == 0) { budget.truncated = true; return null }
                val current = queue.remove()
                if (best[current.label] != current.cost) continue
                budget.remaining--
                val label = current.label
                if (label.state.stationId == destinationId && current.edges.isNotEmpty()) {
                    if (current.edges.last() is MetroEdge.Ride) return current
                    continue
                }
                for (edge in graph.outgoing[label.state].orEmpty()) {
                    if (current.edges.size == root.edges.size && edge in banned) continue
                    if (!canTraverse(edge, label.visited, current.edges.lastOrNull(), label.transfers < maxTransfers)) continue
                    if (profile == Profile.KNOWN_DURATION && edge.durationSeconds == null) continue
                    val next = extend(current, edge)
                    val previous = best[next.label]
                    if (previous == null || next.cost < previous) {
                        best[next.label] = next.cost
                        queue.add(next)
                    }
                }
            }
            return null
        }
        fun offer(candidate: Candidate?) {
            if (candidate != null && queued.add(candidate.edges)) alternatives.add(candidate)
        }

        // A virtual source connects to every boarding pattern; each initial shortest path is queued.
        for (start in graph.states.filter { it.stationId == originId }.sortedBy { it.patternId }) {
            offer(shortest(initial(start), emptySet()))
            if (budget.truncated) break
        }
        while (alternatives.isNotEmpty() && !budget.truncated && accepted.size < limit) {
            val path = alternatives.remove()
            accepted += path
            if (accepted.size == limit) break
            var root = initial(path.start)
            for (index in path.edges.indices) {
                // Remove the next edge of every accepted path sharing this root.
                val banned = accepted.asSequence()
                    .filter { it.start == path.start && it.edges.size > index && it.edges.take(index) == root.edges }
                    .map { it.edges[index] }.toSet()
                offer(shortest(root, banned))
                if (budget.truncated) break
                root = extend(root, path.edges[index])
            }
        }
        return Result(accepted.map { MetroPath(it.edges) }, budget.truncated)
    }
}
