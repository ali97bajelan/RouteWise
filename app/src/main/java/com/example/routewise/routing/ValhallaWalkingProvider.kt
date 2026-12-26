package com.example.routewise.routing

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class WalkingHttpMethod { GET, POST }

data class WalkingHttpRequest(
    val url: String,
    val headers: Map<String, String>,
    val body: String,
    val timeoutMillis: Int,
    val maxResponseBytes: Int,
    val method: WalkingHttpMethod = WalkingHttpMethod.POST,
)

data class WalkingHttpResponse(
    val statusCode: Int,
    val headers: Map<String, String>,
    val body: String,
)

interface WalkingHttpTransport {
    suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse
}

class WalkingResponseTooLargeException : IOException("Provider response exceeded the configured limit")

/** Uses a blocking platform connection only on Dispatchers.IO and disconnects it on cancellation. */
class UrlConnectionWalkingHttpTransport : WalkingHttpTransport {
    override suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse = withContext(Dispatchers.IO) {
        val connection = URL(request.url).openConnection() as HttpURLConnection
        val job = currentCoroutineContext().job
        val cancellation = job.invokeOnCompletion { cause ->
            if (cause is CancellationException) connection.disconnect()
        }
        try {
            connection.requestMethod = request.method.name
            connection.connectTimeout = request.timeoutMillis
            connection.readTimeout = request.timeoutMillis
            request.headers.forEach(connection::setRequestProperty)
            if (request.method == WalkingHttpMethod.POST) {
                connection.doOutput = true
                connection.outputStream.use { output -> output.write(request.body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > request.maxResponseBytes) throw WalkingResponseTooLargeException()
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }.orEmpty()
            val headers = connection.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.orEmpty() }
                .mapValues { it.value?.firstOrNull().orEmpty() }
            WalkingHttpResponse(status, headers, body)
        } catch (error: SocketTimeoutException) {
            throw error
        } finally {
            cancellation.dispose()
            connection.disconnect()
        }
    }
}

interface ProviderClock {
    fun nowMillis(): Long
    suspend fun sleep(millis: Long)
}

object SystemProviderClock : ProviderClock {
    override fun nowMillis(): Long = System.nanoTime() / 1_000_000L
    override suspend fun sleep(millis: Long) {
        if (millis > 0) delay(millis)
    }
}

data class ValhallaWalkingProviderConfig(
    val baseUri: URI,
    val clientId: String,
    val userAgent: String,
    val requestIntervalMillis: Long,
    val maxEndpointSnapGapMeters: Double,
    val sourceId: String,
    val maxConcurrentRequests: Int = 2,
    val requestTimeoutMillis: Long = 12_000,
    val maxRetries: Int = 1,
    val cacheTtlMillis: Long = 0,
    val maxCacheEntries: Int = 256,
    val maxMatrixCells: Int = 100,
    val maxResponseBytes: Int = 4 * 1024 * 1024,
    val publicDemoUseNotified: Boolean = false,
) {
    init {
        require(baseUri.isAbsolute && baseUri.host != null && baseUri.userInfo == null)
        require(baseUri.scheme == "https" || (baseUri.scheme == "http" && baseUri.host in setOf("localhost", "127.0.0.1")))
        require(baseUri.query == null && baseUri.fragment == null)
        require(clientId.isNotBlank() && userAgent.isNotBlank() && sourceId.isNotBlank())
        require(requestIntervalMillis >= 0 && requestTimeoutMillis > 0)
        require(maxEndpointSnapGapMeters.isFinite() && maxEndpointSnapGapMeters >= 0)
        require(maxConcurrentRequests > 0 && maxRetries in 0..3)
        require(cacheTtlMillis >= 0 && maxCacheEntries > 0 && maxMatrixCells > 0 && maxResponseBytes > 0)
        if (baseUri.host.equals("valhalla1.openstreetmap.de", ignoreCase = true)) {
            require(publicDemoUseNotified) { "Notify the Valhalla maintainers before end-user app use of the public demo." }
            require(requestIntervalMillis > 0 && maxConcurrentRequests == 1 && maxRetries == 0 && cacheTtlMillis == 0L) {
                "Public demo requests require a configured interval, one in-flight request, no retries, and no cache."
            }
        }
    }
}

/**
 * Configurable Valhalla route and matrix adapter. No public endpoint is selected by default.
 * Matrix cells with no correlated endpoints remain unverified and need route geometry validation
 * before they can be used for station access selection.
 */
class ValhallaWalkingProvider(
    private val config: ValhallaWalkingProviderConfig,
    private val transport: WalkingHttpTransport = UrlConnectionWalkingHttpTransport(),
    private val clock: ProviderClock = SystemProviderClock,
) : WalkingProvider {
    private val permits = Semaphore(config.maxConcurrentRequests)
    private val rateLimiter = ProviderRateLimiter(config.requestIntervalMillis, clock)
    private val cache = LinkedHashMap<String, CachedValue>(16, 0.75f, true)

    override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
        val body = routeRequest(source, target)
        val key = "route:$body"
        cached<WalkingRouteResult>(key)?.let { return it }
        val result = when (val response = send("route", body, WalkingHttpMethod.GET)) {
            is PostOutcome.Failure -> WalkingRouteResult.Failure(response.error)
            is PostOutcome.Response -> parseRouteResponse(response.value, source, target)
        }
        if (result is WalkingRouteResult.Success || result == WalkingRouteResult.NoRoute) putCache(key, result)
        return result
    }

    override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>): WalkingMatrixResult {
        if (sources.isEmpty() || targets.isEmpty()) return WalkingMatrixResult.Failure(WalkingError.InvalidRequest)
        if (sources.size.toLong() * targets.size > config.maxMatrixCells) {
            return WalkingMatrixResult.Failure(WalkingError.InvalidRequest)
        }
        val body = matrixRequest(sources, targets)
        val key = "matrix:$body"
        cached<WalkingMatrixResult>(key)?.let { return it }
        val result = when (val response = send("sources_to_targets", body, WalkingHttpMethod.POST)) {
            is PostOutcome.Failure -> WalkingMatrixResult.Failure(response.error)
            is PostOutcome.Response -> parseMatrixResponse(response.value, sources, targets)
        }
        if (result is WalkingMatrixResult.Success) putCache(key, result)
        return result
    }

    private suspend fun send(path: String, body: String, method: WalkingHttpMethod): PostOutcome {
        var attempt = 0
        while (true) {
            val response = try {
                rateLimiter.acquire()
                permits.withPermit {
                    withTimeout(config.requestTimeoutMillis) {
                        transport.execute(
                            WalkingHttpRequest(
                                url = requestUrl(path, body, method),
                                headers = buildMap {
                                    put("Accept", "application/json")
                                    if (method == WalkingHttpMethod.POST) {
                                        put("Content-Type", "application/json; charset=utf-8")
                                    }
                                    put("User-Agent", config.userAgent)
                                    put("X-Client-Id", config.clientId)
                                },
                                body = if (method == WalkingHttpMethod.POST) body else "",
                                timeoutMillis = config.requestTimeoutMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                maxResponseBytes = config.maxResponseBytes,
                                method = method,
                            )
                        )
                    }
                }
            } catch (cancelled: TimeoutCancellationException) {
                if (attempt++ < config.maxRetries) {
                    clock.sleep(retryDelayMillis(attempt, null))
                    continue
                }
                return PostOutcome.Failure(WalkingError.TimedOut)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: WalkingResponseTooLargeException) {
                return PostOutcome.Failure(WalkingError.ResponseTooLarge)
            } catch (_: SocketTimeoutException) {
                if (attempt++ < config.maxRetries) {
                    clock.sleep(retryDelayMillis(attempt, null))
                    continue
                }
                return PostOutcome.Failure(WalkingError.TimedOut)
            } catch (_: IOException) {
                if (attempt++ < config.maxRetries) {
                    clock.sleep(retryDelayMillis(attempt, null))
                    continue
                }
                return PostOutcome.Failure(WalkingError.NetworkFailure)
            }

            if (response.statusCode in 200..299) return PostOutcome.Response(response)
            val retryable = response.statusCode == 408 || response.statusCode == 429 || response.statusCode in 500..599
            if (retryable && attempt++ < config.maxRetries) {
                val retryAfter = response.headers.entries.firstOrNull { it.key.equals("Retry-After", ignoreCase = true) }?.value
                clock.sleep(retryDelayMillis(attempt, retryAfter))
                continue
            }
            return PostOutcome.Response(response)
        }
    }

    private fun parseRouteResponse(response: WalkingHttpResponse, source: Coordinate, target: Coordinate): WalkingRouteResult {
        if (response.statusCode !in 200..299) {
            return if (isNoRouteResponse(response.body)) WalkingRouteResult.NoRoute
            else WalkingRouteResult.Failure(responseError(response, matrix = false))
        }
        return try {
            val root = JsonParser.parseString(response.body).asJsonObject
            val trip = root.obj("trip") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            val summary = trip.obj("summary") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            val duration = summary.double("time") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            val kilometers = summary.double("length") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            if (duration < 0 || kilometers < 0) return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            val legs = trip.array("legs") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
            val geometry = mutableListOf<Coordinate>()
            for (element in legs) {
                val shape = element.asJsonObject.string("shape") ?: return WalkingRouteResult.Failure(WalkingError.InvalidResponse)
                val decoded = EncodedPolyline.decode(shape, precision = 6)
                if (geometry.isEmpty()) geometry.addAll(decoded) else geometry.addAll(decoded.drop(1))
            }
            when (val snap = assessRouteSnap(source, target, geometry, config.maxEndpointSnapGapMeters)) {
                SnapAssessment.MissingGeometry -> WalkingRouteResult.Failure(WalkingError.SnapEvidenceMissing)
                is SnapAssessment.Assessed -> {
                    if (snap.exceedsLimit) return WalkingRouteResult.Failure(WalkingError.SnapLimitExceeded)
                    val leg = WalkingLeg(
                        durationSeconds = duration,
                        distanceMeters = kilometers * 1000.0,
                        timingProvenance = providerProvenance(),
                    )
                    WalkingRouteResult.Success(WalkingRoute(leg, geometry))
                }
            }
        } catch (_: RuntimeException) {
            WalkingRouteResult.Failure(WalkingError.InvalidResponse)
        }
    }

    private fun parseMatrixResponse(
        response: WalkingHttpResponse,
        sources: List<Coordinate>,
        targets: List<Coordinate>,
    ): WalkingMatrixResult {
        if (response.statusCode !in 200..299) {
            return if (responseError(response, matrix = true) == WalkingError.Unsupported) {
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
            } else WalkingMatrixResult.Failure(responseError(response, matrix = true))
        }
        return try {
            val matrix = JsonParser.parseString(response.body).asJsonObject.array("sources_to_targets")
                ?: return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
            if (matrix.size() != sources.size) return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
            val rows = matrix.mapIndexed { rowIndex, rowElement ->
                val row = rowElement.asJsonArray
                if (row.size() != targets.size) return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
                row.mapIndexed { columnIndex, cellElement ->
                    val cell = cellElement.asJsonObject
                    val timeElement = cell.get("time")
                    val distanceElement = cell.get("distance")
                    if (timeElement == null || distanceElement == null) return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
                    if (timeElement.isJsonNull || distanceElement.isJsonNull) {
                        if (timeElement.isJsonNull && distanceElement.isJsonNull) WalkingEstimate.NoRoute
                        else return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
                    } else {
                        val seconds = timeElement.asDouble
                        val kilometers = distanceElement.asDouble
                        if (!seconds.isFinite() || !kilometers.isFinite() || seconds < 0 || kilometers < 0) {
                            return WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
                        }
                        val snap = parseMatrixSnap(cell, sources[rowIndex], targets[columnIndex])
                        if (snap is SnapAssessment.Assessed && snap.exceedsLimit) {
                            WalkingEstimate.Failure(WalkingError.SnapLimitExceeded)
                        } else {
                            WalkingEstimate.Reachable(
                                WalkingLeg(seconds, kilometers * 1000.0, providerProvenance()),
                                snap,
                            )
                        }
                    }
                }
            }
            WalkingMatrixResult.Success(rows)
        } catch (_: RuntimeException) {
            WalkingMatrixResult.Failure(WalkingError.InvalidResponse)
        }
    }

    private fun parseMatrixSnap(cell: JsonObject, source: Coordinate, target: Coordinate): SnapAssessment? {
        val names = listOf("begin_lat", "begin_lon", "end_lat", "end_lon")
        val present = names.count(cell::has)
        if (present == 0) return null
        if (present != names.size) throw IllegalArgumentException("Incomplete correlated endpoints")
        val start = Coordinate(cell.get("begin_lat").asDouble, cell.get("begin_lon").asDouble)
        val end = Coordinate(cell.get("end_lat").asDouble, cell.get("end_lon").asDouble)
        return assessRouteSnap(source, target, listOf(start, end), config.maxEndpointSnapGapMeters)
    }

    private fun isNoRouteResponse(body: String): Boolean = try {
        val root = JsonParser.parseString(body).asJsonObject
        val code = root.get("error_code")?.takeIf { it.isJsonPrimitive }?.asInt
        code in setOf(170, 171, 441, 442) ||
            root.get("error")?.asString?.lowercase()?.let { message ->
                "no suitable edges near location" in message ||
                    "no path could be found" in message ||
                    "locations are in unconnected regions" in message
            } == true
    } catch (_: RuntimeException) {
        false
    }

    private fun responseError(response: WalkingHttpResponse, matrix: Boolean): WalkingError {
        return when {
            response.statusCode == 401 || response.statusCode == 403 -> WalkingError.Unauthorized
            response.statusCode == 429 -> WalkingError.RateLimited
            response.statusCode == 408 -> WalkingError.TimedOut
            response.statusCode in 500..599 -> WalkingError.Unavailable
            matrix && response.statusCode in setOf(404, 405, 501) -> WalkingError.Unsupported
            else -> WalkingError.InvalidResponse
        }
    }

    private fun routeRequest(source: Coordinate, target: Coordinate): String {
        val locations = com.google.gson.JsonArray().apply {
            add(location(source))
            add(location(target))
        }
        return JsonObject().apply {
            add("locations", locations)
            addProperty("costing", "pedestrian")
            add("directions_options", JsonObject().apply {
                addProperty("units", "km")
                addProperty("language", "en")
            })
        }.toString()
    }

    private fun requestUrl(path: String, body: String, method: WalkingHttpMethod): String {
        val endpoint = "${config.baseUri.toString().trimEnd('/')}/$path"
        return if (method == WalkingHttpMethod.GET) {
            "$endpoint?json=${java.net.URLEncoder.encode(body, Charsets.UTF_8.name())}"
        } else {
            endpoint
        }
    }

    private fun matrixRequest(sources: List<Coordinate>, targets: List<Coordinate>): String {
        val sourceArray = com.google.gson.JsonArray().apply { sources.forEach { add(location(it)) } }
        val targetArray = com.google.gson.JsonArray().apply { targets.forEach { add(location(it)) } }
        return JsonObject().apply {
            add("sources", sourceArray)
            add("targets", targetArray)
            addProperty("costing", "pedestrian")
            addProperty("units", "kilometers")
            addProperty("verbose", true)
        }.toString()
    }

    private fun location(coordinate: Coordinate) = JsonObject().apply {
        addProperty("lat", coordinate.latitude)
        addProperty("lon", coordinate.longitude)
        addProperty("radius", 5)
    }

    private fun providerProvenance() = TimingProvenance(
        evidence = TimingEvidence.ESTIMATE,
        sources = listOf(TimingSourceReference(
            id = config.sourceId,
            url = config.baseUri.toString(),
        )),
        explanation = "Provider pedestrian-network estimate; access, conditions, and observed walking time are unverified.",
        recordedAt = Instant.now(),
    )

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> cached(key: String): T? = synchronized(cache) {
        val value = cache[key] ?: return@synchronized null
        if (value.expiresAtMillis <= clock.nowMillis()) {
            cache.remove(key)
            null
        } else value.result as T
    }

    private fun putCache(key: String, result: Any) {
        if (config.cacheTtlMillis == 0L) return
        synchronized(cache) {
            cache[key] = CachedValue(clock.nowMillis() + config.cacheTtlMillis, result)
            while (cache.size > config.maxCacheEntries) cache.remove(cache.entries.first().key)
        }
    }

    private data class CachedValue(val expiresAtMillis: Long, val result: Any)
    private sealed interface PostOutcome {
        data class Response(val value: WalkingHttpResponse) : PostOutcome
        data class Failure(val error: WalkingError) : PostOutcome
    }
}

/** Serializes request starts while allowing the caller to bound in-flight connections separately. */
class ProviderRateLimiter(
    private val minimumIntervalMillis: Long,
    private val clock: ProviderClock = SystemProviderClock,
) {
    private val mutex = Mutex()
    private var nextRequestAt = 0L

    init { require(minimumIntervalMillis >= 0) }

    suspend fun acquire() = mutex.withLock {
        val now = clock.nowMillis()
        val wait = (nextRequestAt - now).coerceAtLeast(0)
        if (wait > 0) clock.sleep(wait)
        nextRequestAt = clock.nowMillis() + minimumIntervalMillis
    }
}

private fun retryDelayMillis(attempt: Int, retryAfter: String?): Long {
    val serverDelay = retryAfter?.trim()?.toLongOrNull()?.let { it.coerceAtLeast(0) * 1000 }
    if (serverDelay != null) return serverDelay.coerceAtMost(60_000)
    val exponential = 250L * (1L shl (attempt - 1).coerceIn(0, 6))
    return exponential.coerceAtMost(4_000)
}

private fun JsonObject.obj(name: String): JsonObject? =
    get(name)?.takeIf { it.isJsonObject }?.asJsonObject

private fun JsonObject.array(name: String): com.google.gson.JsonArray? =
    get(name)?.takeIf { it.isJsonArray }?.asJsonArray

private fun JsonObject.string(name: String): String? =
    get(name)?.takeIf { it.isJsonPrimitive }?.asString

private fun JsonObject.double(name: String): Double? =
    get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble
