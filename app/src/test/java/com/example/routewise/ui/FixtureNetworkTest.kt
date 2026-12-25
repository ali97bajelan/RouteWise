package com.example.routewise.ui

import com.example.routewise.routing.RankingPreset
import com.example.routewise.routing.RankingResult
import org.junit.Assert.*
import org.junit.Test

class FixtureNetworkTest {
    @Test fun sampleSessionUsesFictionalRoutesAndDoesNotInventWaitTimes() {
        val session = FixtureNetwork.createSession()
        assertEquals(9, session.pairEvaluations.size)
        assertEquals(3, session.journeys.size)
        assertFalse(session.hasPartialWalkingCoverage)
        assertFalse(session.hasTruncatedMetroSearch)
        assertTrue(session.journeys.all { it.journey.totalDurationSeconds == null })
        assertEquals(RankingResult.TotalDurationUnavailable, session.rerank(RankingPreset.FASTEST).result)
        assertEquals(3, (session.rerank(RankingPreset.BALANCED).result as RankingResult.Available).candidates.size)
        assertTrue(session.journeys.any { it.journey.metro.transfers == 1 })
        fun firstOrigin(preset: RankingPreset): String {
            val ranking = session.rerank(preset)
            val first = (ranking.result as RankingResult.Available).candidates.first()
            return ranking.journeys.getValue(first.candidate.id).access.station.id
        }
        assertEquals("C", firstOrigin(RankingPreset.LEAST_WALKING))
        assertEquals("B", firstOrigin(RankingPreset.FEWEST_TRANSFERS))
    }
}
