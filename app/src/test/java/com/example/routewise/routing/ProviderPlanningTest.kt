package com.example.routewise.routing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderPlanningTest {
    private class FakeProvider : WalkingProvider {
        val matrices = mutableListOf<Pair<List<Coordinate>, List<Coordinate>>>()
        val routes = mutableListOf<Pair<Coordinate, Coordinate>>()
        override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
            matrices += sources to targets
            return WalkingMatrixResult.Success(List(sources.size) {
                List(targets.size) { WalkingEstimate.Reachable(WalkingLeg(60.0, 100.0)) }
            })
        }

        override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
            routes += source to target
            return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(61.0, 101.0), listOf(source, target)))
        }
    }

    @Test fun directionalCollectionUsesOriginToEntranceAndExitToDestinationAndChecksSnaps() = runBlocking {
        val origin = Coordinate(0.0, 0.0)
        val destination = Coordinate(0.0, 0.02)
        val entrance = StationAccess("entrance", Coordinate(0.0, 0.005), true)
        val exit = StationAccess("exit", Coordinate(0.0, 0.015), true)
        val station = CandidateStation("station", Coordinate(0.0, 0.01), listOf(entrance, exit))
        val provider = FakeProvider()
        val result = collectDirectionalWalkingResults(
            provider = provider,
            selector = StationSelector(),
            origin = origin,
            destination = destination,
            stations = listOf(station),
            limits = ProviderPlanningLimits(
                maxFallbackRequestsPerMatrix = 4,
                maxSnapValidationRequests = 4,
                maxEndpointSnapGapMeters = 1.0,
            ),
        )

        assertEquals(listOf(origin), provider.matrices[0].first)
        assertEquals(listOf(entrance.coordinate, exit.coordinate), provider.matrices[0].second)
        assertEquals(listOf(entrance.coordinate, exit.coordinate), provider.matrices[1].first)
        assertEquals(listOf(destination), provider.matrices[1].second)
        assertEquals(listOf(origin to entrance.coordinate, origin to exit.coordinate,
            entrance.coordinate to destination, exit.coordinate to destination), provider.routes)
        assertEquals(setOf(AccessKey("station", "entrance"), AccessKey("station", "exit")), result.originWalks.keys)
        assertEquals(setOf(AccessKey("station", "entrance"), AccessKey("station", "exit")), result.destinationWalks.keys)
        assertEquals(61.0, (result.originWalks.getValue(AccessKey("station", "entrance")) as WalkResult.Reachable).leg.durationSeconds, 0.0)
    }

    @Test fun snapValidationBudgetFailsClosedForUnverifiedMatrixCells() = runBlocking {
        val origin = Coordinate(0.0, 0.0)
        val destination = Coordinate(0.0, 0.02)
        val station = CandidateStation("station", Coordinate(0.0, 0.01))
        val provider = FakeProvider()
        val result = collectDirectionalWalkingResults(
            provider, StationSelector(), origin, destination, listOf(station),
            ProviderPlanningLimits(maxFallbackRequestsPerMatrix = 1, maxSnapValidationRequests = 1, maxEndpointSnapGapMeters = 5.0),
        )
        assertEquals(WalkResult.ProviderFailure(WalkingError.SnapValidationLimitExceeded.name),
            result.destinationWalks.getValue(AccessKey("station", "station")))
    }

    @Test fun fallbackUsesRouteSnapEvidenceWithoutASecondRequestAndEnforcesPolicy() = runBlocking {
        val origin = Coordinate(0.0, 0.0)
        val destination = Coordinate(0.0, 0.02)
        val entrance = Coordinate(0.0, 0.01)
        val station = CandidateStation("station", entrance)
        val calls = mutableListOf<Pair<Coordinate, Coordinate>>()
        val provider = object : WalkingProvider {
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)

            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls += source to target
                val geometry = if (source == origin) listOf(source, target)
                    else listOf(source, target.copy(longitude = target.longitude + 0.001))
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(60.0, 100.0), geometry))
            }
        }

        val result = collectDirectionalWalkingResults(
            provider, StationSelector(), origin, destination, listOf(station),
            ProviderPlanningLimits(maxFallbackRequestsPerMatrix = 1, maxSnapValidationRequests = 0, maxEndpointSnapGapMeters = 5.0),
        )

        assertEquals(listOf(origin to entrance, entrance to destination), calls)
        assertEquals(WalkResult.Reachable(WalkingLeg(60.0, 100.0)), result.originWalks.getValue(AccessKey("station", "station")))
        assertEquals(WalkResult.ProviderFailure(WalkingError.SnapLimitExceeded.name),
            result.destinationWalks.getValue(AccessKey("station", "station")))
    }

    @Test fun fallbackWithoutGeometryFailsClosedWithoutASecondRequest() = runBlocking {
        val station = CandidateStation("station", Coordinate(0.0, 0.01))
        var routeCalls = 0
        val provider = object : WalkingProvider {
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                routeCalls++
                return WalkingRouteResult.Success(WalkingRoute(WalkingLeg(60.0, 100.0), emptyList()))
            }
        }
        val result = collectDirectionalWalkingResults(
            provider, StationSelector(), Coordinate(0.0, 0.0), Coordinate(0.0, 0.02), listOf(station),
            ProviderPlanningLimits(1, 2, 5.0),
        )
        assertEquals(2, routeCalls)
        assertEquals(WalkResult.ProviderFailure(WalkingError.SnapEvidenceMissing.name),
            result.originWalks.getValue(AccessKey("station", "station")))
        assertEquals(WalkResult.ProviderFailure(WalkingError.SnapEvidenceMissing.name),
            result.destinationWalks.getValue(AccessKey("station", "station")))
    }

    @Test fun newestSearchCancelsOlderAndOnlyReturnsNewestValue() = runBlocking {
        val runner = LatestRequestRunner()
        val started = CompletableDeferred<Unit>()
        val older = async {
            runner.runLatest {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        val newer = async { runner.runLatest { "new result" } }
        assertEquals(LatestRequestResult.Current("new result"), newer.await())
        assertEquals(LatestRequestResult.Superseded, older.await())
    }

    @Test fun explicitCancellationPreventsAResultFromBeingCommitted() = runBlocking {
        val runner = LatestRequestRunner()
        val started = CompletableDeferred<Unit>()
        val search = async {
            runner.runLatest {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        runner.cancel()
        assertEquals(LatestRequestResult.Superseded, search.await())
    }
}
