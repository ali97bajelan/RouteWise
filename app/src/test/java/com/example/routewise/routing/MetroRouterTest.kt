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
    @Test fun profilesFindDistinctTransferAndKnownDurationChoices() {
        val patterns = listOf(
            ServicePattern("direct", "direct", "end", listOf("A", "D")),
            ServicePattern("first", "first", "end", listOf("A", "B")),
            ServicePattern("second", "second", "end", listOf("B", "D")),
            ServicePattern("fast", "fast", "end", listOf("A", "D")),
        )
        val edges = listOf(
            MetroEdge.Ride(state("A", "direct"), state("D", "direct"), null, 20),
            MetroEdge.Ride(state("A", "first"), state("B", "first"), 50, 1),
            MetroEdge.Transfer(state("B", "first"), state("B", "second"), 50, 1),
            MetroEdge.Ride(state("B", "second"), state("D", "second"), 50, 1),
            MetroEdge.Ride(state("A", "fast"), state("D", "fast"), 10, 30),
        )
        val router = MetroRouter(MetroGraph(patterns, edges))
        val result = router.routeProfiles("A", "D", limitPerProfile = 1)
        assertEquals(setOf("direct", "first", "fast"), result.paths.map { it.edges.first().from.patternId }.toSet())
        assertEquals(3, result.paths.size)
        assertFalse(result.truncated)
        assertTrue(router.routeProfiles("A", "D", limitPerProfile = 1, maxExpansions = 1).truncated)
    }

    @Test fun alternativesBranchFromSharedPrefixAndReportExhaustedBudget() {
        val patterns = listOf(
            ServicePattern("base", "base", "end", listOf("A", "B", "D")),
            ServicePattern("branch1", "branch1", "end", listOf("B", "D")),
            ServicePattern("branch2", "branch2", "end", listOf("B", "D")),
        )
        val edges = listOf(
            ride("base", "A", "B", 1), ride("base", "B", "D", 1),
            transfer("base", "branch1", "B", 1), ride("branch1", "B", "D", 2),
            transfer("base", "branch2", "B", 1), ride("branch2", "B", "D", 4),
        )
        val router = MetroRouter(MetroGraph(patterns, edges))
        val result = router.route("A", "D", limit = 5)
        assertEquals(listOf(2L, 4L, 6L), result.paths.map { it.edges.sumOf { edge -> edge.searchCost.toLong() } })
        assertEquals(listOf("base", "branch1", "branch2"), result.paths.map { it.edges.last().to.patternId })
        assertFalse(result.truncated)
        assertEquals(result, router.route("A", "D", limit = 5))

        val limited = router.route("A", "D", limit = 5, maxExpansions = 3)
        assertEquals(1, limited.paths.size)
        assertTrue(limited.truncated)
    }

    @Test fun rankedRoutesUseProvidedIntervalsAndKeepUnknownRoutesLast() {
        val patterns = listOf(
            ServicePattern("slow", "slow", "end", listOf("A", "D")),
            ServicePattern("fast", "fast", "end", listOf("A", "B", "D")),
            ServicePattern("unknown", "unknown", "end", listOf("A", "D")),
        )
        val edges = listOf(ride("slow", "A", "D"), ride("fast", "A", "B"),
            ride("fast", "B", "D"), ride("unknown", "A", "D"))
        val intervals = mapOf("slow" to 600, "fast" to 90)
        val router = MetroRouter(MetroGraph(patterns, edges)) { intervals[it.from.patternId] }
        val paths = router.rankedRoutes("A", "D", 3).paths
        assertEquals(listOf("fast", "slow", "unknown"), paths.map { it.edges.first().from.patternId })
        assertEquals(180.0, router.estimatedDurationSeconds(paths[0])!!, 0.0)
        assertNull(router.estimatedDurationSeconds(paths[2]))
    }

    @Test fun boundedRankingMatchesTheBestExhaustivePaths() {
        val patterns = listOf(
            ServicePattern("one", "one", "end", listOf("A", "B")),
            ServicePattern("two", "two", "end", listOf("B", "D")),
            ServicePattern("direct", "direct", "end", listOf("A", "C", "E", "F", "G", "H", "D")),
        )
        val edges = listOf(
            ride("one", "A", "B"), transfer("one", "two", "B"), ride("two", "B", "D"),
        ) + patterns.last().stationIds.zipWithNext { from, to -> ride("direct", from, to) }
        val router = MetroRouter(MetroGraph(patterns, edges))
        val exhaustive = router.allRoutes("A", "D").paths.sortedWith(compareBy<MetroPath>(
            { requireNotNull(estimateMetroDurationSeconds(it)) },
        ))

        // The direct path has the lower combined ride and transfer duration.
        assertEquals(0, exhaustive.first().transfers)
        val best = router.rankedRoutes("A", "D", limit = 1)
        assertEquals(exhaustive.take(1), best.paths)
        assertFalse(best.truncated)
        assertEquals(exhaustive, router.rankedRoutes("A", "D", limit = 5).paths)
        assertTrue(router.rankedRoutes("D", "A", limit = 5).paths.isEmpty())
        assertTrue(router.rankedRoutes("A", "D", limit = 5, maxExpansions = 1).truncated)
    }

    @Test fun enumeratesEverySimpleRouteAcrossBoardingPatterns() {
        val patterns = (1..4).map { id -> ServicePattern("p$id", "l$id", "End", listOf("A", "D")) }
        val graph = MetroGraph(patterns, patterns.map { ride(it.id, "A", "D") })
        val router = MetroRouter(graph)

        val result = router.allRoutes("A", "D")
        assertEquals(patterns.map { it.id }, result.paths.map { it.edges.single().from.patternId })
        assertFalse(result.truncated)
        assertTrue(router.allRoutes("A", "A").paths.isEmpty())

        val limited = router.allRoutes("A", "D", maxExpansions = 2)
        assertEquals(result.paths.take(1), limited.paths)
        assertTrue(limited.truncated)
    }

}
