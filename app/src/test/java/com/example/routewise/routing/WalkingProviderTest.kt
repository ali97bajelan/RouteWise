package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

class WalkingProviderTest {
    private val a = Coordinate(0.0, 0.0)
    private val b = Coordinate(0.0, 0.001)
    private val c = Coordinate(0.0, 0.002)
    private val leg = WalkingLeg(10.0, 12.0)

    private fun <T> runImmediate(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return requireNotNull(outcome).getOrThrow()
    }

    private class FakeProvider(
        var matrixResult: WalkingMatrixResult,
        val response: (Coordinate, Coordinate) -> WalkingRouteResult,
    ) : WalkingProvider {
        val calls = mutableListOf<Pair<Coordinate, Coordinate>>()
        var matrixRequest: Pair<List<Coordinate>, List<Coordinate>>? = null
        override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
            matrixRequest = sources to targets
            return matrixResult
        }
        override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
            calls += source to target
            return response(source, target)
        }
    }

    @Test fun fallbackPreservesDirectionAndPerCellOutcomes() {
        val provider = FakeProvider(WalkingMatrixResult.Failure(WalkingError.Unsupported)) { source, target ->
            when (source to target) {
                a to b -> WalkingRouteResult.Success(WalkingRoute(leg, listOf(a, b)))
                a to c -> WalkingRouteResult.NoRoute
                else -> WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            }
        }
        val result = runImmediate { walkingMatrix(provider, listOf(a, b), listOf(b, c), 4) }
        assertEquals(listOf(a to b, a to c, b to b, b to c), provider.calls)
        assertEquals(WalkingMatrixResult.Success(listOf(
            listOf(WalkingEstimate.Reachable(leg, SnapAssessment.Assessed(0.0, 0.0, false)), WalkingEstimate.NoRoute),
            listOf(WalkingEstimate.Failure(WalkingError.InvalidResponse), WalkingEstimate.Failure(WalkingError.InvalidResponse)),
        )), result)
    }

    @Test fun successfulMatrixPreservesAsymmetricRequestWithoutFallback() {
        val expected = WalkingMatrixResult.Success(listOf(listOf(WalkingEstimate.Reachable(leg))))
        val provider = FakeProvider(expected) { _, _ -> error("unexpected") }
        assertEquals(expected, runImmediate { walkingMatrix(provider, listOf(b), listOf(a), 1) })
        assertEquals(listOf(b) to listOf(a), provider.matrixRequest)
        assertTrue(provider.calls.isEmpty())
    }

    @Test fun fallbackIsBoundedAndDoesNotRetryRateLimits() {
        val provider = FakeProvider(WalkingMatrixResult.Failure(WalkingError.Unsupported)) { _, _ ->
            WalkingRouteResult.Failure(WalkingError.RateLimited)
        }
        assertEquals(WalkingMatrixResult.Failure(WalkingError.FallbackLimitExceeded),
            runImmediate { walkingMatrix(provider, listOf(a, b), listOf(b, c), 3) })
        assertTrue(provider.calls.isEmpty())
        assertEquals(WalkingMatrixResult.Failure(WalkingError.RateLimited),
            runImmediate { walkingMatrix(provider, listOf(a, b), listOf(b, c), 4) })
        assertEquals(1, provider.calls.size)
    }

    @Test fun matrixErrorsAndMalformedShapesDoNotTriggerFallback() {
        val provider = FakeProvider(WalkingMatrixResult.Failure(WalkingError.RateLimited)) { _, _ -> error("unexpected") }
        assertEquals(provider.matrixResult, runImmediate { walkingMatrix(provider, listOf(a), listOf(b), 1) })
        provider.matrixResult = WalkingMatrixResult.Success(listOf(emptyList()))
        assertEquals(WalkingMatrixResult.Failure(WalkingError.InvalidResponse),
            runImmediate { walkingMatrix(provider, listOf(a), listOf(b), 1) })
        assertTrue(provider.calls.isEmpty())
    }

    @Test fun cancellationPropagates() {
        val provider = FakeProvider(WalkingMatrixResult.Failure(WalkingError.Unsupported)) { _, _ -> throw CancellationException() }
        assertThrows(CancellationException::class.java) { runImmediate { walkingMatrix(provider, listOf(a), listOf(b), 1) } }
    }

    @Test fun snapAssessmentRejectsMissingGeometryAndReportsBothGaps() {
        assertEquals(SnapAssessment.MissingGeometry, assessRouteSnap(a, b, listOf(a), 10.0))
        val result = assessRouteSnap(a, c, listOf(b, b), 20.0) as SnapAssessment.Assessed
        assertTrue(result.exceedsLimit)
        assertTrue(result.sourceGapMeters > 100 && result.targetGapMeters > 100)
        assertFalse((assessRouteSnap(a, b, listOf(a, b), 0.0) as SnapAssessment.Assessed).exceedsLimit)
    }
}
