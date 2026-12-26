package com.example.routewise.routing

import org.junit.Assert.assertEquals
import org.junit.Test

class MetroRouteStepsTest {
    private val first = ServicePattern("first", "line1", "forward", listOf("a", "b", "c"))
    private val second = ServicePattern("second", "line2", "forward", listOf("d", "e"))
    private val reverse = ServicePattern("reverse", "line1", "reverse", listOf("c", "b", "a"))
    private fun state(station: String, pattern: ServicePattern) = MetroState(station, pattern.id)
    private fun ride(from: String, to: String, pattern: ServicePattern) =
        MetroEdge.Ride(state(from, pattern), state(to, pattern), null, 1)

    @Test fun groupsDirectRidesAndPreservesReverseStopOrder() {
        val graph = MetroGraph(listOf(first, reverse), emptyList())
        assertEquals(
            listOf(MetroRouteStep.Ride(first, listOf("a", "b", "c"))),
            buildRouteSteps(MetroPath(listOf(ride("a", "b", first), ride("b", "c", first))), graph),
        )
        assertEquals(
            listOf(MetroRouteStep.Ride(reverse, listOf("c", "b", "a"))),
            buildRouteSteps(MetroPath(listOf(ride("c", "b", reverse), ride("b", "a", reverse))), graph),
        )
        assertEquals(emptyList<MetroRouteStep>(), buildRouteSteps(MetroPath(emptyList()), graph))
    }

    @Test fun preservesBothStationsAndLinesForTransfer() {
        val graph = MetroGraph(listOf(first, second), emptyList())
        val transfer = MetroEdge.Transfer(state("c", first), state("d", second), null, 1)
        val path = MetroPath(listOf(ride("a", "b", first), ride("b", "c", first), transfer, ride("d", "e", second)))
        assertEquals(
            listOf(
                MetroRouteStep.Ride(first, listOf("a", "b", "c")),
                MetroRouteStep.Transfer("c", "d", "line1", "line2"),
                MetroRouteStep.Ride(second, listOf("d", "e")),
            ),
            buildRouteSteps(path, graph),
        )
    }
}
