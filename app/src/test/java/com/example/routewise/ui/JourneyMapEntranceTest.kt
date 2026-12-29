package com.example.routewise.ui

import com.example.routewise.data.TehranMetroLine
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroState
import com.example.routewise.routing.ServicePattern
import com.example.routewise.routing.StationAccess
import com.example.routewise.routing.buildRouteSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JourneyMapEntranceTest {
    @Test fun mapUsesRoutingEntrancesAtBothEndsAndKeepsIntermediateStations() {
        val pattern = ServicePattern("p", "line", "forward", listOf("a", "b", "c"))
        val edges = listOf(
            MetroEdge.Ride(MetroState("a", "p"), MetroState("b", "p"), null, 1),
            MetroEdge.Ride(MetroState("b", "p"), MetroState("c", "p"), null, 1),
        )
        val graph = MetroGraph(listOf(pattern), edges)
        val stations = listOf(
            TehranMetroStation("a", "A", "A", "operational", 35.0, 51.0),
            TehranMetroStation("b", "B", "B", "operational", 35.0, 51.1),
            TehranMetroStation("c", "C", "C", "operational", 35.0, 51.2),
        )
        val snapshot = TehranMetroSnapshot("test", "test", stations.associateBy { it.id },
            mapOf("line" to TehranMetroLine("line", "1", "Line", "Line", null)), graph)
        val start = Coordinate(35.0, 51.001)
        val end = Coordinate(35.0, 51.199)
        val candidates = listOf(
            CandidateStation("a", Coordinate(35.0, 51.0), listOf(
                StationAccess("far", Coordinate(35.0, 51.01), true), StationAccess("near", start, true))),
            CandidateStation("c", Coordinate(35.0, 51.2), listOf(StationAccess("exit", end, true))),
        )
        val first = journeyMapEntrance(candidates, "a", Coordinate(35.0, 51.002), null)
        val last = journeyMapEntrance(candidates, "c", Coordinate(35.0, 51.198), null)
        val segments = buildMetroMapLineSegments(buildRouteSteps(MetroPath(edges), graph), snapshot, first, last)
        assertEquals(listOf(start, Coordinate(35.0, 51.1), end), segments.single().coordinates)
        assertNull(journeyMapEntrance(candidates, "a", start, "a"))
        assertNull(journeyMapEntrance(candidates, "missing", start, null))
        assertEquals(Coordinate(35.0, 51.0),
            buildMetroMapLineSegments(buildRouteSteps(MetroPath(edges), graph), snapshot).single().coordinates.first())
    }
}
