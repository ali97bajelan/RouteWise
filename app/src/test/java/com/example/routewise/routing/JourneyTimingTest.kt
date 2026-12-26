package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

/** Synthetic times and station names only. */
class JourneyTimingTest {
    private val synthetic = TimingProvenance(TimingEvidence.SYNTHETIC, explanation = "test fixture")

    private fun selected(id: String, seconds: Double): SelectedStation {
        val point = Coordinate(0.0, 0.0)
        val station = CandidateStation(id, point)
        return SelectedStation(station, station.accessPoints().single(), WalkingLeg(seconds, 10.0, synthetic))
    }

    private fun journey(rideSeconds: Int? = 30, transferSeconds: Int? = 12): PlannedMetroJourney {
        val a = MetroState("a", "one")
        val b = MetroState("b", "one")
        val b2 = MetroState("b", "two")
        val c = MetroState("c", "two")
        val edges = listOf(
            MetroEdge.Ride(a, b, rideSeconds, 30, synthetic),
            MetroEdge.Transfer(b, b2, transferSeconds, 12, synthetic),
            MetroEdge.Ride(b2, c, 40, 40, synthetic),
        )
        return PlannedMetroJourney(selected("a", 10.0), MetroPath(edges), selected("c", 20.0))
    }

    @Test fun unknownWaitsKeepTotalUnknownAndPreserveKnownSubtotal() {
        val timing = journey().timing
        assertEquals(112.0, timing.knownSeconds, 0.0)
        assertNull(timing.totalSeconds)
        assertEquals(listOf(TimingKind.INITIAL_WAIT, TimingKind.TRANSFER_WAIT), timing.missing.map { it.kind })
        assertEquals(RankingResult.TotalDurationUnavailable,
            JourneyRanker().rank(listOf(RankingCandidate.fromJourney("sample", journey())), RankingPreset.FASTEST))
    }

    @Test fun explicitWaitsProduceCompleteTotalAndFeedRanking() {
        val value = journey().copy(waits = WaitingTimes(
            initial = WaitDuration(5.0, TimingEvidence.SYNTHETIC, "fixture"),
            transfers = mapOf(0 to WaitDuration(7.0, TimingEvidence.ESTIMATE, "fixture estimate")),
        ))
        assertEquals(124.0, value.knownDurationSeconds, 0.0)
        assertEquals(124.0, value.totalDurationSeconds!!, 0.0)
        assertEquals(TimingEvidence.ESTIMATE, value.timing.components.single { it.kind == TimingKind.TRANSFER_WAIT }.evidence)
        assertEquals(TimingConfidence.SYNTHETIC, value.timing.confidence)
        val ranked = JourneyRanker().rank(listOf(RankingCandidate.fromJourney("sample", value)), RankingPreset.FASTEST)
        assertTrue(ranked is RankingResult.Available)
    }

    @Test fun unknownEdgesRemainUnknownEvenWithKnownWaits() {
        val value = journey(rideSeconds = null, transferSeconds = null).copy(waits = WaitingTimes(
            initial = WaitDuration(5.0, TimingEvidence.SYNTHETIC, "fixture"),
            transfers = mapOf(0 to WaitDuration(7.0, TimingEvidence.SYNTHETIC, "fixture")),
        ))
        assertNull(value.totalDurationSeconds)
        assertEquals(82.0, value.knownDurationSeconds, 0.0)
        assertEquals(listOf(TimingKind.METRO_RIDE, TimingKind.TRANSFER_WALK), value.timing.missing.map { it.kind })
    }

    @Test fun completeButUnattributedDurationsCannotEnableFastestRanking() {
        val plain = journey().copy(waits = WaitingTimes(
            initial = WaitDuration(5.0, TimingEvidence.SYNTHETIC, "fixture"),
            transfers = mapOf(0 to WaitDuration(7.0, TimingEvidence.SYNTHETIC, "fixture")),
        ))
        val unattributed = plain.copy(access = plain.access.copy(walking = WalkingLeg(plain.access.walking.durationSeconds, 10.0)))
        assertNull(unattributed.totalDurationSeconds)
        assertEquals(TimingConfidence.UNATTRIBUTED, unattributed.timing.confidence)
        assertEquals(RankingResult.TotalDurationUnavailable,
            JourneyRanker().rank(listOf(RankingCandidate.fromJourney("plain", unattributed)), RankingPreset.FASTEST))
    }

    @Test fun invalidOrUnattributedWaitsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { WaitDuration(-1.0, TimingEvidence.SYNTHETIC, "fixture") }
        assertThrows(IllegalArgumentException::class.java) { WaitDuration(1.0, TimingEvidence.ESTIMATE, "") }
        assertThrows(IllegalArgumentException::class.java) { WaitDuration(1.0, TimingEvidence.UNSPECIFIED, "unknown") }
        assertThrows(IllegalArgumentException::class.java) {
            calculateJourneyTiming(journey(), WaitingTimes(transfers = mapOf(1 to WaitDuration(1.0, TimingEvidence.SYNTHETIC, "fixture"))))
        }
    }
}
