package com.example.routewise.ui

import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TimetableSchedule
import com.example.routewise.routing.*
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteDurationBarTest {
    private val p1 = ServicePattern("r1:active-0", "7", "B", listOf("A", "B"))
    private val p2 = ServicePattern("r2:active-0", "6", "C", listOf("B", "C"))
    private val first = MetroEdge.Ride(MetroState("A", p1.id), MetroState("B", p1.id), null, 1)
    private val second = MetroEdge.Ride(MetroState("B", p2.id), MetroState("C", p2.id), null, 1)
    private val edges = listOf(first, MetroEdge.Transfer(first.to, second.from, null, 1), second)
    private val graph = MetroGraph(listOf(p1, p2), edges)
    private fun walk(seconds: Double) = WalkingRouteResult.Success(WalkingRoute(WalkingLeg(seconds, 100.0), emptyList()))
    private val journey = LocationJourney(StationPair("A", "C"), MetroPath(edges), walk(300.0), walk(180.0))
    private val ready = LocalDateTime.parse("2026-12-26T09:59:00")
    private val timetable = MetroTimetable(listOf(
        TimetableSchedule("r1", "WEEKDAY", listOf("A", "B"), listOf(listOf(36000, 36600))),
        TimetableSchedule("r2", "WEEKDAY", listOf("B", "C"), listOf(listOf(36840, 37080))),
    ))

    @Test fun usesRideDurationsWithoutTransferOrWaitingTime() {
        assertEquals(
            listOf(DurationBarSegment(300.0), DurationBarSegment(600.0, "7"), DurationBarSegment(240.0, "6"), DurationBarSegment(180.0)),
            durationBarSegments(journey, graph, timetable, ready, false, true),
        )
    }

    @Test fun usesTimetableIntervalsAndOmitsUnknownData() {
        assertEquals(
            listOf(DurationBarSegment(300.0), DurationBarSegment(600.0, "7"), DurationBarSegment(240.0, "6"), DurationBarSegment(180.0)),
            durationBarSegments(journey, graph, timetable, null, false, false),
        )
        assertNull(durationBarSegments(journey, graph, null, null, false, false))
        assertNull(durationBarSegments(journey.copy(egress = null), graph, null, null, false, false))
    }
}
