package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

/** All names, services and durations in these tests are synthetic. */
class MetroRouterTest {
    private fun state(station: String, pattern: String) = MetroState(station, pattern)
    private fun ride(pattern: String, from: String, to: String, seconds: Int? = 10) =
        MetroEdge.Ride(state(from, pattern), state(to, pattern), seconds, seconds ?: 10)
    private fun transfer(fromPattern: String, toPattern: String, station: String, seconds: Int? = 5) =
        MetroEdge.Transfer(state(station, fromPattern), state(station, toPattern), seconds, seconds ?: 5)

    private fun fixture(): MetroRouter {
        val patterns = listOf(
            ServicePattern("red-east", "red", "East terminus", listOf("A", "B", "C", "D")),
            ServicePattern("red-west", "red", "West terminus", listOf("D", "C", "B", "A")),
            ServicePattern("blue", "blue", "Blue terminus", listOf("B", "X", "D")),
            ServicePattern("branch", "red", "Branch terminus", listOf("B", "Y")),
            ServicePattern("isolated", "other", "Other", listOf("P", "Q")),
        )
        val edges = listOf(
            ride("red-east", "A", "B"), ride("red-east", "B", "C"), ride("red-east", "C", "D"),
            ride("red-west", "D", "C"), ride("red-west", "C", "B"), ride("red-west", "B", "A"),
            ride("blue", "B", "X", null), ride("blue", "X", "D"),
            ride("branch", "B", "Y"), ride("isolated", "P", "Q"),
            transfer("red-east", "blue", "B"), transfer("red-east", "branch", "B"),
            transfer("blue", "red-west", "D"), transfer("red-west", "red-east", "B"),
        )
        return MetroRouter(MetroGraph(patterns, edges))
    }

    @Test fun directAndTransferAlternativesHaveCorrectStopsAndUnknownTime() {
        val result = fixture().route("A", "D")
        assertEquals(2, result.paths.size)
        assertFalse(result.truncated)
        val direct = result.paths[0]
        assertEquals(3, direct.stops)
        assertEquals(0, direct.transfers)
        assertEquals(30L, direct.durationSeconds)
        assertEquals("red-east", direct.edges.first().from.patternId)
        val alternative = result.paths[1]
        assertEquals(3, alternative.stops)
        assertEquals(1, alternative.transfers)
        assertEquals(25L, alternative.knownDurationSeconds)
        assertNull(alternative.durationSeconds)
        assertEquals("blue", alternative.edges.last().to.patternId)
    }

    @Test fun branchDirectionAndReverseServiceAreExplicit() {
        val branch = fixture().route("A", "Y").paths.single()
        assertEquals(listOf("red-east", "branch", "branch"), branch.edges.map { it.to.patternId })
        assertEquals(2, branch.stops)
        assertEquals("red-west", fixture().route("D", "A").paths.first().edges.first().from.patternId)
        assertTrue(fixture().route("Y", "A").paths.isEmpty())
    }

    @Test fun sameStationDisconnectedAndTransferLimit() {
        assertTrue(fixture().route("A", "A").paths.isEmpty())
        assertTrue(fixture().route("A", "Q").paths.isEmpty())
        assertEquals(1, fixture().route("A", "D", maxTransfers = 0).paths.size)
    }

    @Test fun searchLimitIsReported() {
        val result = fixture().route("A", "D", maxExpansions = 1)
        assertTrue(result.paths.isEmpty())
        assertTrue(result.truncated)
    }

    @Test fun invalidDirectedEdgesAndDuplicateEdgesAreRejected() {
        val pattern = ServicePattern("p", "l", "end", listOf("A", "B", "C"))
        assertThrows(IllegalArgumentException::class.java) { MetroGraph(listOf(pattern), listOf(ride("p", "A", "C"))) }
        val edge = ride("p", "A", "B")
        assertThrows(IllegalArgumentException::class.java) { MetroGraph(listOf(pattern), listOf(edge, edge.copy(durationSeconds = 20))) }
    }

    @Test fun routeCannotRevisitAStationViaAnotherPattern() {
        val patterns = listOf(
            ServicePattern("one", "one", "one", listOf("A", "B")),
            ServicePattern("two", "two", "two", listOf("B", "A", "D")),
        )
        val graph = MetroGraph(patterns, listOf(ride("one", "A", "B"), transfer("one", "two", "B"), ride("two", "B", "A"), ride("two", "A", "D")))
        val paths = MetroRouter(graph).route("A", "D").paths
        assertEquals(1, paths.size)
        assertEquals("two", paths.single().edges.single().from.patternId)
    }
}
