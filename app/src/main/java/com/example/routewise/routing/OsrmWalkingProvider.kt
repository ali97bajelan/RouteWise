package com.example.routewise.routing

import com.google.gson.JsonParser
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/**
 * Best-effort pedestrian routes through the public OSRM FOSSGIS demo.
 *
 * Requests are serialized and paced at the public-demo cadence, with no retries or cache. This is
 * not a production availability commitment.
 */
class OsrmWalkingProvider(
    private val transport: WalkingHttpTransport = OkHttpWalkingHttpTransport(),
    clock: ProviderClock = SystemProviderClock,
) : WalkingProvider {
    private val requestMutex = Mutex()
    private val rateLimiter = ProviderRateLimiter(MINIMUM_REQUEST_INTERVAL_MILLIS, clock)

    override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
        val response = try {
            requestMutex.withLock {
                rateLimiter.acquire()
                withTimeout(REQUEST_TIMEOUT_MILLIS) {
                    transport.execute(
                        WalkingHttpRequest(
                            url = routeUrl(source, target),
                            headers = mapOf(
                                "Accept" to "application/json",
                                "User-Agent" to USER_AGENT,
                            ),
                            body = "",
                            timeoutMillis = REQUEST_TIMEOUT_MILLIS.toInt(),
                            maxResponseBytes = MAX_RESPONSE_BYTES,
                            method = WalkingHttpMethod.GET,
                        ),
                    )
                }
            }
        } catch (error: TimeoutCancellationException) {
            return WalkingRouteResult.Failure(WalkingError.TimedOut)
        } catch (error: CancellationException) {
            throw error
        } catch (error: WalkingResponseTooLargeException) {
            return WalkingRouteResult.Failure(WalkingError.ResponseTooLarge)
        } catch (error: SocketTimeoutException) {
            return WalkingRouteResult.Failure(WalkingError.TimedOut)
        } catch (error: IOException) {
            return WalkingRouteResult.Failure(WalkingError.NetworkFailure)
        } catch (error: Exception) {
            return WalkingRouteResult.Failure(WalkingError.NetworkFailure)
        }

        if (response.statusCode !in 200..299) {
            return when {
                response.statusCode == 401 || response.statusCode == 403 ->
                    WalkingRouteResult.Failure(WalkingError.Unauthorized)
                response.statusCode == 429 ->
                    WalkingRouteResult.Failure(WalkingError.RateLimited)
                response.statusCode == 408 ->
                    WalkingRouteResult.Failure(WalkingError.TimedOut)
                response.statusCode in 500..599 ->
                    WalkingRouteResult.Failure(WalkingError.Unavailable)
                else -> parseNoRoute(response.body)
                    ?: WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            }
        }

        return try {
            val root = JsonParser.parseString(response.body).asJsonObject
            when (root.get("code")?.asString) {
                "NoRoute", "NoSegment" -> WalkingRouteResult.NoRoute
                "Ok" -> parseSuccessfulRoute(root, source, target)
                else -> WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            }
        } catch (error: RuntimeException) {
            WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        }
    }

    override suspend fun matrix(
        sources: List<Coordinate>,
        targets: List<Coordinate>,
    ): WalkingMatrixResult = WalkingMatrixResult.Failure(WalkingError.Unsupported)

    private fun parseSuccessfulRoute(
        root: com.google.gson.JsonObject,
        source: Coordinate,
        target: Coordinate,
    ): WalkingRouteResult {
        val route = root.getAsJsonArray("routes")
            ?.firstOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        val durationSeconds = route.get("duration")?.takeIf { it.isJsonPrimitive }?.asDouble
            ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        val distanceMeters = route.get("distance")?.takeIf { it.isJsonPrimitive }?.asDouble
            ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        if (!durationSeconds.isFinite() || durationSeconds < 0 ||
            !distanceMeters.isFinite() || distanceMeters < 0
        ) {
            return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        }

        val coordinates = route.getAsJsonObject("geometry")
            ?.getAsJsonArray("coordinates")
            ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        val geometry = coordinates.map { pairElement ->
            val pair = pairElement.takeIf { it.isJsonArray }?.asJsonArray
                ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            if (pair.size() < 2 || !pair[0].isJsonPrimitive || !pair[1].isJsonPrimitive) {
                return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            }
            Coordinate(pair[1].asDouble, pair[0].asDouble)
        }
        if (geometry.size < 2) return WalkingRouteResult.Failure(WalkingError.SnapEvidenceMissing)

        val snap = assessRouteSnap(source, target, geometry, MAX_ENDPOINT_SNAP_GAP_METERS)
        if (snap !is SnapAssessment.Assessed) {
            return WalkingRouteResult.Failure(WalkingError.SnapEvidenceMissing)
        }
        if (snap.exceedsLimit) return WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded)

        val provenance = TimingProvenance(
            evidence = TimingEvidence.ESTIMATE,
            sources = listOf(
                TimingSourceReference(
                    id = "OSRM FOSSGIS public foot demo",
                    url = BASE_URL,
                ),
            ),
            explanation = "Public OSM pedestrian-network estimate; station access, snapped connectors, conditions, and observed walking time are unverified.",
            recordedAt = Instant.now(),
        )
        return WalkingRouteResult.Success(
            WalkingRoute(
                leg = WalkingLeg(durationSeconds, distanceMeters, provenance),
                geometry = geometry,
            ),
        )
    }

    private fun parseNoRoute(body: String): WalkingRouteResult.NoRoute? = try {
        val code = JsonParser.parseString(body).asJsonObject.get("code")?.asString
        if (code == "NoRoute" || code == "NoSegment") WalkingRouteResult.NoRoute else null
    } catch (error: RuntimeException) {
        null
    }

    private fun routeUrl(source: Coordinate, target: Coordinate): String =
        "$BASE_URL/route/v1/foot/" +
            "${source.longitude},${source.latitude};${target.longitude},${target.latitude}" +
            "?overview=full&geometries=geojson&steps=false&alternatives=false"

    private companion object {
        const val BASE_URL = "https://routing.openstreetmap.de/routed-foot"
        const val USER_AGENT = "RouteWise/1.0 (Android)"
        const val REQUEST_TIMEOUT_MILLIS = 12_000L
        const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
        const val MINIMUM_REQUEST_INTERVAL_MILLIS = 1_000L
        const val MAX_ENDPOINT_SNAP_GAP_METERS = 75.0
    }
}

/** Screen-scoped cache. Exact, ordered coordinates preserve entrance choice and direction. */
internal class CachedWalkingProvider(
    private val delegate: WalkingProvider,
    private val clock: ProviderClock = SystemProviderClock,
) : WalkingProvider by delegate {
    private data class Entry(val expiresAt: Long, val result: WalkingRouteResult.Success)
    private val cache = LinkedHashMap<Pair<Coordinate, Coordinate>, Entry>(32, 0.75f, true)
    private val mutex = Mutex()

    override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult = mutex.withLock {
        val key = source to target
        cache.entries.removeAll { it.value.expiresAt <= clock.nowMillis() }
        cache[key]?.let { return@withLock it.result }
        val result = delegate.route(source, target)
        if (result is WalkingRouteResult.Success) {
            cache[key] = Entry(clock.nowMillis() + 15 * 60_000L, result)
            if (cache.size > 32) cache.remove(cache.keys.first())
        }
        result
    }
}
