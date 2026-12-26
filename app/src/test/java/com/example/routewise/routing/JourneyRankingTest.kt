package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

class JourneyRankingTest {
    private fun candidate(id: String, total: Double?, walk: Double, transfers: Int) = RankingCandidate(id, total, walk, transfers)
    private fun RankingResult.available() = this as RankingResult.Available
    private val complete = listOf(candidate("fast", 100.0, 60.0, 2), candidate("walk", 200.0, 20.0, 1), candidate("transfer", 150.0, 40.0, 0))

    @Test fun presetsRerankSameCandidatesUsingRequestedMetrics() {
        val ranker = JourneyRanker()
        assertEquals("fast", ranker.rank(complete, RankingPreset.FASTEST).available().candidates.first().candidate.id)
        assertEquals("walk", ranker.rank(complete, RankingPreset.LEAST_WALKING).available().candidates.first().candidate.id)
        assertEquals("transfer", ranker.rank(complete, RankingPreset.FEWEST_TRANSFERS).available().candidates.first().candidate.id)
        val balanced = ranker.rank(complete, RankingPreset.BALANCED).available()
        assertEquals(listOf("transfer", "fast", "walk"), balanced.candidates.map { it.candidate.id })
        assertEquals(0.4, balanced.candidates.first().score, 0.000001)
        assertEquals(RankingMetric.entries.toSet(), balanced.comparedMetrics)
    }

    @Test fun missingTotalDisablesFastestAndBalancedRenormalizes() {
        val candidates = listOf(candidate("a", null, 10.0, 2), candidate("b", 100.0, 20.0, 0))
        val ranker = JourneyRanker()
        assertEquals(RankingResult.TotalDurationUnavailable, ranker.rank(candidates, RankingPreset.FASTEST))
        val balanced = ranker.rank(candidates, RankingPreset.BALANCED).available()
        assertEquals(setOf(RankingMetric.WALKING_DURATION, RankingMetric.TRANSFERS), balanced.comparedMetrics)
        assertEquals(listOf("a", "b"), balanced.candidates.map { it.candidate.id })
        assertEquals(0.4, balanced.candidates.first().score, 0.000001)
        assertEquals(0.6, balanced.candidates.last().score, 0.000001)
    }

    @Test fun constantMetricsContributeZeroAndStableIdBreaksTies() {
        val tied = listOf(candidate("z", 100.0, 20.0, 1), candidate("a", 100.0, 20.0, 1))
        val result = JourneyRanker().rank(tied, RankingPreset.BALANCED).available()
        assertEquals(listOf("a", "z"), result.candidates.map { it.candidate.id })
        assertTrue(result.candidates.all { it.score == 0.0 })
    }

    @Test fun tieBreakersExcludeIncomparableTotalTime() {
        val candidates = listOf(candidate("z", 200.0, 10.0, 1), candidate("a", null, 10.0, 1))
        val result = JourneyRanker().rank(candidates, RankingPreset.LEAST_WALKING).available()
        assertEquals(listOf("a", "z"), result.candidates.map { it.candidate.id })
    }

    @Test fun customWeightsAndUnavailableOnlyWeightedMetric() {
        val onlyTime = JourneyRanker(RankingWeights(totalDuration = 1.0, walkingDuration = 0.0, transfers = 0.0))
        assertEquals(RankingResult.NoWeightedComparableMetrics, onlyTime.rank(listOf(candidate("a", null, 10.0, 0)), RankingPreset.BALANCED))
        assertEquals("fast", onlyTime.rank(complete, RankingPreset.BALANCED).available().candidates.first().candidate.id)
    }

    @Test fun explanationsUseOnlyComparedMetricsAndDiscloseScoreTies() {
        val ranker = JourneyRanker()
        val incomplete = listOf(candidate("a", null, 10.0, 2), candidate("b", 100.0, 20.0, 0))
        val explanation = explainRanking(ranker.rank(incomplete, RankingPreset.BALANCED))!!
        assertEquals(setOf(RankingMetric.WALKING_DURATION, RankingMetric.TRANSFERS), explanation.comparedMetrics)
        assertFalse(explanation.firstScoreTied)
        assertEquals(setOf(RankingMetric.WALKING_DURATION), explanation.leaderBestMetrics)
        assertEquals(setOf(RankingMetric.TRANSFERS), explanation.leaderTradeoffMetrics)
        val tied = listOf(candidate("z", 100.0, 20.0, 1), candidate("a", 100.0, 20.0, 1))
        assertTrue(explainRanking(ranker.rank(tied, RankingPreset.FEWEST_TRANSFERS))!!.firstScoreTied)
        assertEquals(setOf(RankingMetric.TRANSFERS), explainRanking(ranker.rank(tied, RankingPreset.FEWEST_TRANSFERS))!!.comparedMetrics)
        assertNull(explainRanking(ranker.rank(incomplete, RankingPreset.FASTEST)))
        assertNull(explainRanking(ranker.rank(emptyList(), RankingPreset.BALANCED)))
    }

    @Test fun balancedExplanationNamesTradeoffsWhenLeaderIsBestOnNoSingleMetric() {
        val candidates = listOf(
            candidate("balanced", 88.0, 25.6, 1),
            candidate("walk-heavy", 80.0, 64.0, 2),
            candidate("time-heavy", 100.0, 0.0, 0),
        )
        val explanation = explainRanking(JourneyRanker().rank(candidates, RankingPreset.BALANCED))!!
        assertEquals("balanced", (JourneyRanker().rank(candidates, RankingPreset.BALANCED) as RankingResult.Available)
            .candidates.first().candidate.id)
        assertTrue(explanation.leaderBestMetrics.isEmpty())
        assertEquals(RankingMetric.entries.toSet(), explanation.leaderTradeoffMetrics)
    }

    @Test fun rejectsInvalidValuesAndDuplicateIds() {
        assertThrows(IllegalArgumentException::class.java) { RankingWeights(0.0, 0.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { candidate("x", 5.0, 10.0, 0) }
        assertThrows(IllegalArgumentException::class.java) { candidate("x", null, Double.NaN, 0) }
        assertThrows(IllegalArgumentException::class.java) { JourneyRanker().rank(listOf(complete[0], complete[0]), RankingPreset.FASTEST) }
        assertTrue(JourneyRanker().rank(emptyList(), RankingPreset.FASTEST).available().candidates.isEmpty())
    }
}
