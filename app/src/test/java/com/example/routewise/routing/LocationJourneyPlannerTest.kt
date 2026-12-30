package com.example.routewise.routing

import com.example.routewise.ui.PlannerSearchController
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationJourneyPlannerTest {
    @Test fun endpointPrefetchFindsThreeStationsAndSearchReusesBothMatrices() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val starts = (1..4).map { station("start$it", origin.copy(longitude = 51.0 + it * 0.001)) }
        val ends = (1..4).map { station("end$it", destination.copy(longitude = 51.2 - it * 0.001)) }
        val calls = mutableListOf<Pair<List<Coordinate>, List<Coordinate>>>()
        val delegate = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult = error("Unexpected route")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                calls += sources to targets
                return WalkingMatrixResult.Success(sources.map {
                    targets.map { WalkingEstimate.Reachable(WalkingLeg(60.0, 100.0)) }
                })
            }
        }
        val provider = PrefetchedWalkingProvider(delegate)
        val controller = PlannerSearchController(provider, useMatrices = true)
        controller.prefetchWalkingEstimates(origin, starts + ends, boarding = true)
        controller.prefetchWalkingEstimates(destination, starts + ends, boarding = false)
        assertEquals(listOf(origin) to starts.take(3).map { it.coordinate }, calls[0])
        assertEquals(ends.take(3).map { it.coordinate } to listOf(destination), calls[1])
        val planner = LocationJourneyPlanner(provider, useMatrices = true) { from, to, _ ->
            MetroRouter.Result(if (from == "start1" && to == "end1") listOf(path(from, to, 1)) else emptyList(), false)
        }
        val result = planner.plan(origin, destination, starts + ends)
        assertEquals(2, calls.size)
        assertEquals(120.0, result.journeys.single().walkingSeconds!!, 0.0)
    }

    @Test fun matrixModeUsesTwoDirectionalRequestsAndRetainsUnverifiedEstimates() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val starts = (1..3).map { station("start$it", origin.copy(longitude = 51.0 + it * 0.001)) }
        val ends = (1..3).map { station("end$it", destination.copy(longitude = 51.2 - it * 0.001)) }
        val calls = mutableListOf<Pair<List<Coordinate>, List<Coordinate>>>()
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Geometry must not be fetched during comparison")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                calls += sources to targets
                return WalkingMatrixResult.Success(sources.map {
                    targets.map { WalkingEstimate.Reachable(WalkingLeg(60.0, 100.0)) }
                })
            }
        }
        val planner = LocationJourneyPlanner(provider, useMatrices = true) { from, to, _ ->
            MetroRouter.Result(listOf(path(from, to, 1)), false)
        }
        val result = planner.plan(origin, destination, starts + ends)
        assertEquals(2, calls.size)
        assertEquals(listOf(origin) to starts.map { it.coordinate }, calls[0])
        assertEquals(ends.map { it.coordinate } to listOf(destination), calls[1])
        assertEquals(9, result.journeys.size)
        assertTrue(result.journeys.all { it.accessRoute?.isMatrixEstimate == true && it.egressRoute?.isMatrixEstimate == true })
        assertEquals(120.0, result.journeys.first().walkingSeconds!!, 0.0)
    }

    @Test fun matrixRejectsExcessiveEndpointSnapping() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val from = station("from", origin.copy(longitude = 51.001))
        val to = station("to", destination.copy(longitude = 51.199))
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Unexpected geometry request")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Success(sources.map {
                    targets.map { WalkingEstimate.Reachable(
                        WalkingLeg(10.0, 20.0), SnapAssessment.Assessed(100.0, 0.0, false),
                    ) }
                })
        }
        val planner = LocationJourneyPlanner(provider, useMatrices = true) { start, end, _ ->
            MetroRouter.Result(if (start == "from" && end == "to") listOf(path(start, end, 1)) else emptyList(), false)
        }
        val result = planner.plan(origin, destination, listOf(from, to))
        assertEquals(WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded), result.journeys.single().access)
        assertEquals(WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded), result.journeys.single().egress)
    }

    @Test fun matrixFailureRemainsVisibleAndExplicitStationNeedsNoMatrix() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val from = station("from", origin)
        val to = station("to", destination.copy(longitude = 51.199))
        var matrices = 0
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Unexpected geometry request")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
                matrices++
                assertEquals(listOf(destination), targets)
                return WalkingMatrixResult.Failure(WalkingError.NetworkFailure)
            }
        }
        val planner = LocationJourneyPlanner(provider, useMatrices = true) { start, end, _ ->
            MetroRouter.Result(if (start == "from" && end == "to") listOf(path(start, end, 1)) else emptyList(), false)
        }
        val result = planner.plan(origin, destination, listOf(from, to), originStationId = "from")
        assertEquals(1, matrices)
        assertEquals(0.0, result.journeys.single().accessRoute!!.leg.durationSeconds, 0.0)
        assertEquals(WalkingRouteResult.Failure(WalkingError.NetworkFailure), result.journeys.single().egress)
        assertTrue(result.hasIncompleteWalking)
    }

    @Test fun offlineRoutesRemainComparableAndReportDistinctWalkingGaps() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val from = station("from", origin.copy(longitude = 51.001))
        val to = station("to", destination.copy(longitude = 51.199))
        var calls = 0
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls++
                return WalkingRouteResult.Failure(WalkingError.NetworkFailure)
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider) { start, end, _ ->
            MetroRouter.Result(if (start == "from" && end == "to") listOf(path(start, end, 2), path(start, end, 1)) else emptyList(), false)
        }
        val stations = listOf(from, to)
        val stationPlan = planner.plan(origin, destination, stations, "from", "to")
        assertEquals(0, calls)
        assertEquals(listOf(1, 2), stationPlan.journeys.map { it.metroStops })
        assertTrue(walkingAvailability(stationPlan.journeys).isEmpty())

        val offline = planner.plan(origin, destination, stations)
        assertEquals(2, calls)
        assertTrue(offline.hasReducedShortlist)
        assertEquals(listOf(1, 2), offline.journeys.map { it.metroStops })
        assertEquals(setOf(WalkingAvailability.TEMPORARILY_UNAVAILABLE), walkingAvailability(offline.journeys))
        LocationJourneyOrder.entries.forEach { order ->
            assertEquals(offline.journeys.toSet(), orderLocationJourneys(offline.journeys, order).toSet())
        }
        assertEquals(2, calls)
        val option = offline.journeys.first()
        assertEquals(
            setOf(WalkingAvailability.MISSING_ENTRANCE, WalkingAvailability.NO_ROUTE, WalkingAvailability.OTHER_FAILURE),
            walkingAvailability(listOf(option.copy(access = null, egress = WalkingRouteResult.NoRoute),
                option.copy(access = WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded), egress = WalkingRouteResult.NoRoute))),
        )
    }

    @Test fun publishesBeforeDelayedFailureAndKeepsMissingEntranceUnknown() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val from = station("from", origin.copy(longitude = 51.001))
        val to = CandidateStation("to", destination.copy(longitude = 51.199))
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls++
                started.complete(Unit)
                release.await()
                return WalkingRouteResult.Failure(WalkingError.TimedOut)
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider) { start, end, _ ->
            MetroRouter.Result(if (start == "from" && end == "to") listOf(path(start, end, 1)) else emptyList(), false)
        }
        val updates = mutableListOf<LocationJourneyPlan>()
        val search = async { planner.plan(origin, destination, listOf(from, to)) { updates += it } }
        withTimeout(5_000) { started.await() }
        assertEquals(1, updates.size)
        assertTrue(updates.single().updating)
        assertNull(updates.single().journeys.single().access)
        release.complete(Unit)
        val result = withTimeout(5_000) { search.await() }
        assertEquals(WalkingRouteResult.Failure(WalkingError.TimedOut), result.journeys.single().access)
        assertNull(result.journeys.single().egress)
        assertTrue(result.hasIncompleteWalking)
        assertTrue(!result.updating)
        assertEquals(1, calls)
    }

    @Test fun evaluatesNineNearestStationPairsAndSharesDirectionalWalkingLegs() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val starts = (1..4).map { station("start$it", origin.copy(longitude = origin.longitude + it * 0.001)) }
        val ends = (1..4).map { station("end$it", destination.copy(longitude = destination.longitude - it * 0.001)) }
        val metroFinished = CompletableDeferred<Unit>()
        val requests = mutableListOf<Pair<Coordinate, Coordinate>>()
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                requests += source to target
                // Remaining metro work must not depend on the first walking response.
                withTimeout(5_000) { metroFinished.await() }
                if (target == starts[2].coordinate) return WalkingRouteResult.Failure(WalkingError.TimedOut)
                val distance = when (target) {
                    starts[0].coordinate -> 100.0
                    starts[1].coordinate -> 300.0
                    else -> if (source == ends[1].coordinate) 200.0 else 50.0
                }
                val seconds = when {
                    target == starts[0].coordinate -> 120.0
                    target == starts[1].coordinate -> 260.0
                    source == ends[0].coordinate -> 140.0
                    source == ends[1].coordinate -> 40.0
                    else -> 80.0
                }
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(seconds, distance), listOf(source, target)))
            }

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val metroRequests = mutableListOf<StationPair>()
        val planner = LocationJourneyPlanner(walkingProvider) { from, to, _ ->
            val pair = StationPair(from, to)
            metroRequests += pair
            if (metroRequests.size == 9) metroFinished.complete(Unit)
            val paths = when (pair) {
                StationPair("start2", "end1") -> listOf(path(from, to, 1), path(from, to, 3))
                StationPair("start1", "end3") -> emptyList()
                else -> listOf(path(from, to, 2))
            }
            MetroRouter.Result(paths, truncated = pair == StationPair("start3", "end3"))
        }

        val updates = mutableListOf<LocationJourneyPlan>()
        val result = planner.plan(origin, destination, (starts + ends).reversed()) {
            if (updates.isEmpty()) assertTrue(requests.isEmpty())
            updates += it
        }
        assertTrue(updates.all { it.updating })
        assertTrue(!result.updating)
        assertEquals(StationPair("start1", "end1"), updates.first().journeys.single().pair)
        assertNull(updates.first().journeys.single().walkingSeconds)
        assertEquals(120.0, updates[1].journeys.single().accessRoute!!.leg.durationSeconds, 0.0)
        assertEquals(listOf(1, 1, 1, 2, 4, 6, 8), updates.map { plan -> plan.journeys.map { it.pair }.distinct().size })
        assertEquals(result.journeys, updates.last().journeys)

        assertEquals(starts.take(3).flatMap { from -> ends.take(3).map { to -> StationPair(from.id, to.id) } }, metroRequests)
        assertEquals((0..2).flatMap { listOf(origin to starts[it].coordinate, ends[it].coordinate to destination) }, requests)
        assertEquals(9, result.journeys.size)
        assertEquals(
            listOf(400.0, 500.0, 520.0, 540.0, 580.0, 760.0, null, null, null),
            result.journeys.map { it.rankingSeconds },
        )
        val fastest = result.journeys.first()
        val fastestMetro = result.journeys.single { it.metroStops == 1 }
        assertEquals(2, fastest.metroStops)
        assertEquals(300.0, fastest.walkingMeters)
        assertEquals(150.0, result.journeys[1].walkingMeters)
        assertNull(result.journeys.last().walkingMeters)
        val longerMetro = result.journeys.single { it.metroStops == 3 }
        assertSame(fastestMetro.accessRoute, longerMetro.accessRoute)
        assertSame(fastestMetro.egressRoute, longerMetro.egressRoute)
        assertTrue(result.hasIncompleteWalking)
        assertTrue(result.hasTruncatedMetroSearch)
        assertEquals(3, result.originCandidates)
        assertEquals(3, result.destinationCandidates)
        assertEquals(3, result.connectedOrigins)
        assertEquals(3, result.connectedDestinations)
        assertTrue(!result.hasUnconnectedCandidates && !result.hasReducedShortlist)
        val byWalking = orderLocationJourneys(result.journeys, LocationJourneyOrder.LEAST_WALKING)
        assertEquals(
            result.journeys.mapNotNull { it.walkingSeconds }.sorted(),
            byWalking.mapNotNull { it.walkingSeconds },
        )
        assertTrue(byWalking.takeLast(3).all { it.walkingSeconds == null })
        assertEquals(result.journeys, orderLocationJourneys(result.journeys, LocationJourneyOrder.ESTIMATED_EFFORT))
        assertEquals(LocationOrderExplanation.LEADER, explainLocationOrder(result.journeys, LocationJourneyOrder.ESTIMATED_EFFORT))
        assertEquals(LocationOrderExplanation.TIED_LEADER, explainLocationOrder(
            orderLocationJourneys(result.journeys, LocationJourneyOrder.FEWEST_TRANSFERS), LocationJourneyOrder.FEWEST_TRANSFERS,
        ))
        assertEquals(LocationOrderExplanation.SINGLE_OPTION, explainLocationOrder(result.journeys.take(1), LocationJourneyOrder.LEAST_WALKING))
        assertNull(explainLocationOrder(emptyList(), LocationJourneyOrder.LEAST_WALKING))
        assertEquals(6, requests.size)
    }

    @Test fun sharingTheNearestStationStillReturnsJourneysBetweenOtherStationPairs() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.0001)
        val startEntrance = origin.copy(longitude = 51.00002)
        val endEntrance = origin.copy(longitude = 51.00009)
        val shared = station("shared", origin, endEntrance, startEntrance)
        val otherEntrance = origin.copy(longitude = 51.001)
        val other = station("other", origin.copy(longitude = 51.0015), origin.copy(longitude = 51.002), otherEntrance)
        val requests = mutableListOf<Pair<Coordinate, Coordinate>>()
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                requests += source to target
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(100.0, 100.0), listOf(source, target)))
            }

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { from, to, _ ->
            assertTrue(from != to)
            MetroRouter.Result(listOf(path(from, to, 1)), truncated = false)
        }

        val result = planner.plan(origin, destination, listOf(shared, other))

        assertEquals(
            setOf(StationPair("shared", "other"), StationPair("other", "shared")),
            result.journeys.map { it.pair }.toSet(),
        )
        assertEquals(
            listOf(origin to startEntrance, otherEntrance to destination, origin to otherEntrance, endEntrance to destination),
            requests,
        )
        assertTrue(result.journeys.all { it.walkingMeters == 200.0 })
    }

    @Test fun missingEntrancesKeepMetroResultsWithoutRequestingStationCenterWalks() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.2)
        val from = CandidateStation("from", origin)
        val to = CandidateStation("to", destination)
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("A walking request requires a mapped entrance")

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { start, end, _ ->
            MetroRouter.Result(listOf(path(start, end, 1)), truncated = false)
        }

        val result = planner.plan(origin, destination, listOf(from, to))

        assertEquals(2, result.journeys.size)
        assertTrue(result.hasIncompleteWalking)
        assertTrue(result.journeys.all { it.access == null && it.egress == null && it.walkingMeters == null })
        assertEquals(LocationOrderExplanation.WALKING_UNAVAILABLE, explainLocationOrder(result.journeys, LocationJourneyOrder.ESTIMATED_EFFORT))
        assertEquals(LocationOrderExplanation.WALKING_UNAVAILABLE, explainLocationOrder(result.journeys, LocationJourneyOrder.LEAST_WALKING))
    }

    @Test fun effortUsesIntervalDurationsAndUnknownMetroIsLast() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.1)
        val from = station("from", origin)
        val to = station("to", destination)
        val slow = path("from", "to", 1)
        val fast = path("from", "to", 2)
        val unknown = path("from", "to", 3)
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Walking is not needed for selected stations")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider, metroDuration = {
            when (it) { slow -> 600.0; fast -> 180.0; else -> null }
        }) { start, end, _ ->
            MetroRouter.Result(if (start == "from" && end == "to") listOf(slow, unknown, fast) else emptyList(), false)
        }
        val result = planner.plan(origin, destination, listOf(from, to), "from", "to")
        assertEquals(listOf(fast, slow, unknown), result.journeys.map { it.metro })
        assertEquals(listOf(180.0, 600.0, null), result.journeys.map { it.rankingSeconds })
        assertEquals(listOf(fast, slow, unknown),
            orderLocationJourneys(result.journeys, LocationJourneyOrder.BALANCED).map { it.metro })
    }

    @Test fun aTransferUsesFourMinutesInTheRouteRanking() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.2)
        val from = station("from", origin)
        val to = station("to", destination)
        val directFive = path(from.id, to.id, 5)
        val directSix = path(from.id, to.id, 6)
        val directSeven = path(from.id, to.id, 7)
        val beforeTransfer = MetroState("transfer", "first")
        val afterTransfer = MetroState("transfer", "second")
        val withTransfer = MetroPath(listOf(
            MetroEdge.Ride(MetroState(from.id, "first"), beforeTransfer, 120, 1),
            MetroEdge.Transfer(beforeTransfer, afterTransfer, null, 1),
            MetroEdge.Ride(afterTransfer, MetroState(to.id, "second"), 120, 1),
        ))
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("The points are already at the entrances")

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { start, _, _ ->
            val paths = if (start == from.id) listOf(withTransfer, directSeven, directSix, directFive) else emptyList()
            MetroRouter.Result(paths, truncated = false)
        }

        val result = planner.plan(origin, destination, listOf(from, to))

        assertEquals(listOf(withTransfer, directFive, directSix, directSeven), result.journeys.map { it.metro })
        assertEquals(
            listOf(directFive, directSix, directSeven, withTransfer),
            orderLocationJourneys(result.journeys, LocationJourneyOrder.FEWEST_TRANSFERS).map { it.metro },
        )
    }

    @Test fun balancedOrderTradesEffortAgainstTransfersAndKeepsUnknownWalksLast() {
        val point = Coordinate(35.0, 51.0)
        val walking = WalkingRouteResult.Success(WalkingRoute(WalkingLeg(0.0, 0.0), listOf(point, point)))
        val transferFrom = MetroState("transfer", "first")
        val transferTo = MetroState("transfer", "second")
        val transferPath = MetroPath(listOf(
            MetroEdge.Ride(MetroState("from", "first"), transferFrom, 120, 1),
            MetroEdge.Transfer(transferFrom, transferTo, null, 1),
            MetroEdge.Ride(transferTo, MetroState("to", "second"), 120, 1),
        ))
        val pair = StationPair("from", "to")
        val fastTransfer = LocationJourney(pair, transferPath, walking, walking)
        val direct = LocationJourney(pair, path("from", "to", 7), walking, walking)
        val longDirect = LocationJourney(pair, path("from", "to", 20), walking, walking)
        val unknown = LocationJourney(pair, path("from", "to", 1), null, walking)
        val options = listOf(fastTransfer, direct, longDirect, unknown)

        val ordered = orderLocationJourneys(options, LocationJourneyOrder.BALANCED)
        assertEquals(listOf(direct, fastTransfer, longDirect, unknown), ordered)
        val scores = balancedLocationScores(ordered)
        assertEquals(0.5 * 360.0 / 1920.0, scores[0]!!, 0.000001)
        assertEquals(0.2, scores[1]!!, 0.000001)
        assertEquals(0.5, scores[2]!!, 0.000001)
        assertNull(scores[3])
        assertTrue(balancedLocationScores(emptyList()).isEmpty())
        assertEquals(LocationOrderExplanation.LEADER, explainLocationOrder(ordered, LocationJourneyOrder.BALANCED))
        assertEquals(LocationOrderExplanation.TIED_LEADER, explainLocationOrder(listOf(direct, direct), LocationJourneyOrder.BALANCED))
        assertEquals(LocationOrderExplanation.WALKING_UNAVAILABLE,
            explainLocationOrder(listOf(unknown, unknown), LocationJourneyOrder.BALANCED))
        assertEquals(listOf(unknown), orderLocationJourneys(listOf(unknown), LocationJourneyOrder.BALANCED))
    }

    @Test fun walkingOrderExplainsExactTiesRatherThanRoundedMinutes() {
        val point = Coordinate(35.0, 51.0)
        fun walk(seconds: Double) = WalkingRouteResult.Success(
            WalkingRoute(WalkingLeg(seconds, seconds), listOf(point, point)),
        )
        val pair = StationPair("from", "to")
        val metro = path("from", "to", 1)
        val shorter = LocationJourney(pair, metro, walk(61.0), walk(0.0))
        val longer = LocationJourney(pair, metro, walk(119.0), walk(0.0))
        val unknown = LocationJourney(pair, metro, null, walk(0.0))
        val ordered = orderLocationJourneys(listOf(unknown, longer, shorter), LocationJourneyOrder.LEAST_WALKING)

        // Both estimates display as two minutes, but the unrounded values differ.
        assertEquals(listOf(shorter, longer, unknown), ordered)
        assertEquals(LocationOrderExplanation.LEADER, explainLocationOrder(ordered, LocationJourneyOrder.LEAST_WALKING))
        assertEquals(
            LocationOrderExplanation.TIED_LEADER,
            explainLocationOrder(listOf(shorter, shorter.copy(), unknown), LocationJourneyOrder.LEAST_WALKING),
        )
        assertEquals(
            LocationOrderExplanation.TIED_LEADER,
            explainLocationOrder(listOf(shorter, unknown), LocationJourneyOrder.FEWEST_TRANSFERS),
        )
    }

    @Test fun limitsTheOverallListAfterRankingAcrossStationPairs() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.2)
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("A walking request requires a mapped entrance")

            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { from, to, limit ->
            assertEquals(10, limit)
            MetroRouter.Result((1..limit).map { path(from, to, it) }, truncated = false)
        }

        val updates = mutableListOf<LocationJourneyPlan>()
        val result = planner.plan(
            origin, destination, listOf(CandidateStation("from", origin), CandidateStation("to", destination)),
        ) { updates += it }

        val opened = updates.first().journeys.last().metro
        assertTrue(result.journeys.none { it.metro == opened })
        assertTrue(result.allJourneys.any { it.metro == opened })
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 4, 4, 5, 5), result.journeys.map { it.metroStops })
    }

    @Test fun deduplicatesDirectedPathsBeforeApplyingTheResultLimit() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = origin.copy(longitude = 51.2)
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Selected stations require no walking request")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { from, to, _ ->
            val paths = (1..10).map { path(from, to, it) }
            MetroRouter.Result(listOf(paths.first(), paths.first().copy()) + paths.drop(1), truncated = false)
        }

        val result = planner.plan(
            origin, destination, listOf(station("from", origin), station("to", destination)), "from", "to",
        )

        assertEquals((1..10).toList(), result.journeys.map { it.metroStops })
        assertEquals(10, result.journeys.size)
        assertTrue(!result.hasReducedShortlist && !result.hasUnconnectedCandidates)
    }

    @Test fun reportsCandidatesWithoutConnectingMetroPathsAndReducedShortlists() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val starts = (1..3).map { CandidateStation("start$it", origin.copy(longitude = 51.0 + it * 0.001)) }
        val ends = (1..3).map { CandidateStation("end$it", destination.copy(longitude = 51.2 - it * 0.001)) }
        val walkingProvider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult =
                error("Stations have no mapped entrances")
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(walkingProvider) { from, to, _ ->
            val paths = if (from == "start3" || to == "end2") emptyList() else listOf(path(from, to, 1))
            MetroRouter.Result(paths, truncated = false)
        }

        val result = planner.plan(origin, destination, starts + ends)
        assertEquals(3, result.originCandidates)
        assertEquals(3, result.destinationCandidates)
        assertEquals(2, result.connectedOrigins)
        assertEquals(2, result.connectedDestinations)
        assertTrue(result.hasUnconnectedCandidates)
        assertTrue(!result.hasReducedShortlist)

        val reduced = planner.plan(origin, destination, listOf(starts[0], ends[0]))
        assertEquals(2, reduced.originCandidates)
        assertEquals(2, reduced.destinationCandidates)
        assertTrue(reduced.hasReducedShortlist)
    }

    @Test fun progressiveResultsKeepDisplacedPathInAllJourneysWithUpdatedWalking() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val first = station("first", origin.copy(longitude = 51.001))
        val second = station("second", origin.copy(longitude = 51.002))
        val end = station("end", destination.copy(longitude = 51.199))
        val chosen = path("first", "end", 10)
        val secondWalkStarted = CompletableDeferred<Unit>()
        val releaseSecondWalk = CompletableDeferred<Unit>()
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                if (target == second.coordinate) {
                    secondWalkStarted.complete(Unit)
                    releaseSecondWalk.await()
                }
                val seconds = if (target == first.coordinate) 600.0 else 60.0
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(seconds, 100.0), listOf(source, target)))
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider) { from, to, _ ->
            val paths = when (from to to) {
                "first" to "end" -> (1..10).map { path(from, to, it) }
                "second" to "end" -> listOf(path(from, to, 1))
                else -> emptyList()
            }
            MetroRouter.Result(paths, truncated = false)
        }
        val updates = mutableListOf<LocationJourneyPlan>()
        val search = async {
            planner.plan(origin, destination, listOf(first, second, end), destinationStationId = "end") {
                updates += it
            }
        }
        withTimeout(5_000) { secondWalkStarted.await() }
        assertTrue(updates.first().journeys.any { it.metro == chosen })
        releaseSecondWalk.complete(Unit)
        val result = withTimeout(5_000) { search.await() }

        assertEquals(10, result.journeys.size)
        assertTrue(result.journeys.none { it.metro == chosen })
        val retained = result.allJourneys.single { it.metro == chosen }
        assertEquals(600.0, retained.accessRoute!!.leg.durationSeconds, 0.0)
        // A manually selected destination is already at the platform, so egress is zero.
        assertEquals(0.0, retained.egressRoute!!.leg.durationSeconds, 0.0)
        assertEquals(11, result.allJourneys.size)
    }

    @Test fun cancellationAfterProviderReturnsStopsRemainingRequestsAndDiscardsResults() = runBlocking {
        val origin = Coordinate(35.0, 51.0)
        val destination = Coordinate(35.0, 51.2)
        val from = station("from", origin.copy(longitude = 51.001))
        val to = station("to", destination.copy(longitude = 51.199))
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls++
                started.complete(Unit)
                withContext(NonCancellable) { release.await() }
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(60.0, 100.0), listOf(source, target)))
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider) { start, end, _ ->
            MetroRouter.Result(listOf(path(start, end, 1)), truncated = false)
        }
        val search = async { planner.plan(origin, destination, listOf(from, to)) }
        started.await()
        search.cancel()
        release.complete(Unit)
        search.join()

        assertTrue(search.isCancelled)
        assertEquals(1, calls)
    }

    @Test fun cancelledSearchCannotPublishOverItsReplacement() = runBlocking {
        val aOrigin = Coordinate(35.0, 51.0)
        val aDestination = Coordinate(35.0, 51.2)
        val bOrigin = Coordinate(36.0, 51.0)
        val bDestination = Coordinate(36.0, 51.2)
        val aStarted = CompletableDeferred<Unit>()
        val releaseA = CompletableDeferred<Unit>()
        val requests = mutableListOf<Pair<Coordinate, Coordinate>>()
        val provider = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                requests += source to target
                if (source == aOrigin) {
                    aStarted.complete(Unit)
                    withContext(NonCancellable) { releaseA.await() }
                }
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(60.0, 100.0), listOf(source, target)))
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val planner = LocationJourneyPlanner(provider) { from, to, _ ->
            val paths = if ((from == "aFrom" && to == "aTo") || (from == "bFrom" && to == "bTo")) {
                listOf(path(from, to, 1))
            } else emptyList()
            MetroRouter.Result(paths, truncated = false)
        }
        var displayed: LocationJourneyPlan? = null
        val a = async {
            displayed = planner.plan(aOrigin, aDestination, listOf(
                station("aFrom", aOrigin.copy(longitude = 51.001)),
                station("aTo", aDestination.copy(longitude = 51.199)),
            )) { displayed = it }
        }
        withTimeout(5_000) { aStarted.await() }
        assertEquals(StationPair("aFrom", "aTo"), displayed!!.journeys.single().pair)
        a.cancel()
        val b = async {
            displayed = planner.plan(bOrigin, bDestination, listOf(
                station("bFrom", bOrigin.copy(longitude = 51.001)),
                station("bTo", bDestination.copy(longitude = 51.199)),
            )) { displayed = it }
        }
        withTimeout(5_000) { b.await() }
        val replacement = displayed!!
        assertEquals(StationPair("bFrom", "bTo"), replacement.journeys.single().pair)
        assertTrue(!replacement.updating)
        val count = requests.size
        LocationJourneyOrder.entries.forEach { orderLocationJourneys(replacement.journeys, it) }
        assertEquals(count, requests.size)
        releaseA.complete(Unit)
        withTimeout(5_000) { a.join() }
        assertTrue(a.isCancelled)
        assertSame(replacement, displayed)
        assertEquals(count, requests.size)
    }

    private fun station(id: String, coordinate: Coordinate, vararg entrances: Coordinate): CandidateStation {
        val positions = entrances.toList().ifEmpty { listOf(coordinate) }
        return CandidateStation(id, coordinate, positions.mapIndexed { index, point ->
            StationAccess("$id-$index", point, isEntrance = true)
        })
    }

    private fun path(from: String, to: String, stops: Int): MetroPath {
        val ids = listOf(from) + (1 until stops).map { "intermediate$it" } + to
        return MetroPath(ids.zipWithNext { a, b ->
            MetroEdge.Ride(MetroState(a, "test"), MetroState(b, "test"), 120, 1)
        })
    }
}
