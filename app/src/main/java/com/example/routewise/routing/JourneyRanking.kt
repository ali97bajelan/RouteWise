package com.example.routewise.routing

enum class RankingPreset { FASTEST, LEAST_WALKING, FEWEST_TRANSFERS, BALANCED }
enum class RankingMetric { TOTAL_DURATION, WALKING_DURATION, TRANSFERS }

/** One already-deduplicated journey. Total duration is null when any required component is unknown. */
data class RankingCandidate(
    val id: String,
    val totalDurationSeconds: Double?,
    val walkingSeconds: Double,
    val transfers: Int,
) {
    init {
        require(id.isNotBlank())
        require(totalDurationSeconds == null || (totalDurationSeconds.isFinite() && totalDurationSeconds >= 0))
        require(walkingSeconds.isFinite() && walkingSeconds >= 0 && transfers >= 0)
        require(totalDurationSeconds == null || totalDurationSeconds >= walkingSeconds)
    }

    companion object {
        fun fromJourney(id: String, journey: PlannedMetroJourney) = RankingCandidate(
            id, journey.totalDurationSeconds, journey.walkingSeconds, journey.metro.transfers,
        )
    }
}

data class RankingWeights(val totalDuration: Double = 0.50, val walkingDuration: Double = 0.30, val transfers: Double = 0.20) {
    init {
        require(listOf(totalDuration, walkingDuration, transfers).all { it.isFinite() && it >= 0 })
        require(totalDuration + walkingDuration + transfers > 0 && (totalDuration + walkingDuration + transfers).isFinite())
    }
}

data class RankedCandidate(val candidate: RankingCandidate, val score: Double)

sealed interface RankingResult {
    data class Available(val candidates: List<RankedCandidate>, val comparedMetrics: Set<RankingMetric>) : RankingResult
    data object TotalDurationUnavailable : RankingResult
    data object NoWeightedComparableMetrics : RankingResult
}

/** Describes the actual comparison, including the leader's metric tradeoffs and score ties. */
data class RankingExplanation(
    val comparedMetrics: Set<RankingMetric>,
    val firstScoreTied: Boolean,
    val leaderBestMetrics: Set<RankingMetric>,
    val leaderTradeoffMetrics: Set<RankingMetric>,
)

fun explainRanking(result: RankingResult): RankingExplanation? {
    val available = result as? RankingResult.Available ?: return null
    val first = available.candidates.firstOrNull() ?: return null
    fun metric(candidate: RankingCandidate, key: RankingMetric): Double = when (key) {
        RankingMetric.TOTAL_DURATION -> candidate.totalDurationSeconds ?: Double.POSITIVE_INFINITY
        RankingMetric.WALKING_DURATION -> candidate.walkingSeconds
        RankingMetric.TRANSFERS -> candidate.transfers.toDouble()
    }
    val bestMetrics = available.comparedMetrics.filterTo(linkedSetOf()) { key ->
        val bestValue = available.candidates.minOf { metric(it.candidate, key) }
        metric(first.candidate, key) == bestValue
    }
    return RankingExplanation(
        comparedMetrics = available.comparedMetrics,
        firstScoreTied = available.candidates.drop(1).any { it.score == first.score },
        leaderBestMetrics = bestMetrics,
        leaderTradeoffMetrics = available.comparedMetrics - bestMetrics,
    )
}

/** Pure reranking over a deduplicated candidate set; no network requests or known-time substitution. */
class JourneyRanker(private val weights: RankingWeights = RankingWeights()) {
    fun rank(candidates: List<RankingCandidate>, preset: RankingPreset): RankingResult {
        require(candidates.map { it.id }.distinct().size == candidates.size) { "Candidate IDs must be unique" }
        val durationComparable = candidates.all { it.totalDurationSeconds != null }
        if (preset == RankingPreset.FASTEST && !durationComparable) return RankingResult.TotalDurationUnavailable
        if (candidates.isEmpty()) return RankingResult.Available(emptyList(), emptySet())

        val usedWeights = when (preset) {
            RankingPreset.FASTEST -> mapOf(RankingMetric.TOTAL_DURATION to 1.0)
            RankingPreset.LEAST_WALKING -> mapOf(RankingMetric.WALKING_DURATION to 1.0)
            RankingPreset.FEWEST_TRANSFERS -> mapOf(RankingMetric.TRANSFERS to 1.0)
            RankingPreset.BALANCED -> buildMap {
                if (durationComparable && weights.totalDuration > 0) put(RankingMetric.TOTAL_DURATION, weights.totalDuration)
                if (weights.walkingDuration > 0) put(RankingMetric.WALKING_DURATION, weights.walkingDuration)
                if (weights.transfers > 0) put(RankingMetric.TRANSFERS, weights.transfers)
            }
        }
        if (usedWeights.isEmpty()) return RankingResult.NoWeightedComparableMetrics

        fun metric(candidate: RankingCandidate, key: RankingMetric): Double = when (key) {
            RankingMetric.TOTAL_DURATION -> requireNotNull(candidate.totalDurationSeconds)
            RankingMetric.WALKING_DURATION -> candidate.walkingSeconds
            RankingMetric.TRANSFERS -> candidate.transfers.toDouble()
        }
        val ranges = usedWeights.keys.associateWith { key ->
            val values = candidates.map { metric(it, key) }
            values.min() to values.max()
        }
        val weightSum = usedWeights.values.sum()
        val ranked = candidates.map { candidate ->
            val score = usedWeights.entries.sumOf { (key, weight) ->
                val (minimum, maximum) = ranges.getValue(key)
                val normalized = if (minimum == maximum) 0.0 else (metric(candidate, key) - minimum) / (maximum - minimum)
                normalized * (weight / weightSum)
            }
            RankedCandidate(candidate, score)
        }.sortedWith(compareBy<RankedCandidate>({ it.score },
            { if (durationComparable) it.candidate.totalDurationSeconds!! else 0.0 },
            { it.candidate.walkingSeconds }, { it.candidate.transfers }, { it.candidate.id }))
        return RankingResult.Available(ranked, usedWeights.keys)
    }
}
