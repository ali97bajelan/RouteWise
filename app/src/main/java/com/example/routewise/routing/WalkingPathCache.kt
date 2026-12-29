package com.example.routewise.routing

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val PATH_LIMIT = 1_000
private const val PATH_TTL_MILLIS = 30L * 24 * 60 * 60 * 1_000
private const val MAX_ENTRY_BYTES = 8 * 1024 * 1024

internal data class CachedWalkingPath(
    @field:SerializedName("id") val id: String,
    @field:SerializedName("provider") val provider: String,
    @field:SerializedName("source") val source: Coordinate,
    @field:SerializedName("target") val target: Coordinate,
    @field:SerializedName("fetchedAtMillis") val fetchedAtMillis: Long,
    @field:SerializedName("seconds") val seconds: Double,
    @field:SerializedName("meters") val meters: Double,
    @field:SerializedName("geometry") val geometry: List<Coordinate>,
    @field:SerializedName("sourceId") val sourceId: String?,
    @field:SerializedName("sourceUrl") val sourceUrl: String?,
    @field:SerializedName("explanation") val explanation: String?,
    @Transient val byteCount: Long = 0,
)

internal data class WalkingCacheState(val paths: List<CachedWalkingPath> = emptyList(), val bytes: Long = 0)

/** Small files live in noBackupFilesDir; expiration and eviction run when the cache is accessed. */
internal class WalkingPathCache(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val maxPaths: Int = PATH_LIMIT,
    private val ttlMillis: Long = PATH_TTL_MILLIS,
) {
    init { require(maxPaths > 0 && ttlMillis > 0) }
    private val mutex = Mutex()
    private val gson = Gson()
    private var loaded = false
    private var revision = 0L
    private val paths = linkedMapOf<String, CachedWalkingPath>()
    private val mutableState = MutableStateFlow(WalkingCacheState())
    val state: StateFlow<WalkingCacheState> = mutableState

    internal data class Lookup(val route: WalkingRoute?, val revision: Long)

    suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock { loadAndPrune(); publish() }
    }

    suspend fun lookup(provider: String, source: Coordinate, target: Coordinate): Lookup = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadAndPrune()
            publish()
            val entry = paths.values.firstOrNull { it.provider == provider && it.source == source && it.target == target }
            Lookup(entry?.toRoute(), revision)
        }
    }

    suspend fun putIfUnchanged(provider: String, source: Coordinate, target: Coordinate, route: WalkingRoute, expectedRevision: Long) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loadAndPrune()
                if (revision != expectedRevision || route.isMatrixEstimate || route.geometry.size < 2) return@withLock
                if (!directory.exists() && !directory.mkdirs()) throw IOException("Cannot create walking cache")
                val existing = paths.values.firstOrNull { it.provider == provider && it.source == source && it.target == target }
                val id = existing?.id ?: UUID.randomUUID().toString()
                val provenance = route.leg.timingProvenance
                val firstSource = provenance?.sources?.firstOrNull()
                val entry = CachedWalkingPath(
                    id, provider, source, target, now(), route.leg.durationSeconds, route.leg.distanceMeters,
                    route.geometry.toList(), firstSource?.id, firstSource?.url, provenance?.explanation,
                )
                val bytes = gson.toJson(entry).toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_ENTRY_BYTES) return@withLock
                val targetFile = file(id)
                val temporary = File(directory, "$id.tmp")
                try {
                    temporary.writeBytes(bytes)
                    if (!temporary.renameTo(targetFile)) throw IOException("Cannot save walking path")
                } finally {
                    temporary.delete()
                }
                paths[id] = entry.copy(byteCount = targetFile.length())
                while (paths.size > maxPaths) {
                    val oldest = paths.values.minBy { it.fetchedAtMillis }
                    deleteFile(oldest.id)
                    paths.remove(oldest.id)
                }
                publish()
            }
        }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadAndPrune()
            if (id in paths) {
                deleteFile(id)
                paths.remove(id)
            }
            revision++
            publish()
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadAndPrune()
            revision++
            try {
                paths.keys.toList().forEach { id ->
                    deleteFile(id)
                    paths.remove(id)
                }
            } finally {
                publish()
            }
        }
    }

    private fun loadAndPrune() {
        if (!loaded) {
            if (directory.exists() && !directory.isDirectory) throw IOException("Walking cache is not a directory")
            val files = if (directory.exists()) directory.listFiles() ?: throw IOException("Cannot list walking cache") else emptyArray()
            files.forEach { item ->
                if (item.extension == "tmp") {
                    if (!item.delete()) throw IOException("Cannot remove temporary cache file")
                } else if (item.extension == "json") {
                    val entry = try {
                        if (item.length() !in 1..MAX_ENTRY_BYTES.toLong()) null
                        else gson.fromJson(item.readText(), CachedWalkingPath::class.java)
                    } catch (_: RuntimeException) {
                        null
                    }
                    if (entry != null && valid(entry) && item.name == "${entry.id}.json") {
                        paths[entry.id] = entry.copy(byteCount = item.length())
                    } else if (!item.delete()) {
                        throw IOException("Cannot remove invalid walking cache entry")
                    }
                }
            }
            loaded = true
        }
        val expired = paths.values.filter { now() - it.fetchedAtMillis >= ttlMillis }
        expired.forEach { entry -> deleteFile(entry.id); paths.remove(entry.id) }
        while (paths.size > maxPaths) {
            val oldest = paths.values.minBy { it.fetchedAtMillis }
            deleteFile(oldest.id)
            paths.remove(oldest.id)
        }
    }

    private fun valid(path: CachedWalkingPath?): Boolean = try {
        path != null && UUID.fromString(path.id).toString() == path.id &&
            path.provider.isNotBlank() && path.fetchedAtMillis >= 0 &&
            path.seconds.isFinite() && path.seconds >= 0 && path.meters.isFinite() && path.meters >= 0 &&
            path.geometry.size in 2..100_000 &&
            (listOf(path.source, path.target) + path.geometry).all {
                it.latitude.isFinite() && it.latitude in -90.0..90.0 &&
                    it.longitude.isFinite() && it.longitude in -180.0..180.0
            }
    } catch (_: RuntimeException) { false }

    private fun CachedWalkingPath.toRoute(): WalkingRoute {
        val provenance = if (!sourceId.isNullOrBlank() && !sourceUrl.isNullOrBlank() && !explanation.isNullOrBlank()) {
            TimingProvenance(TimingEvidence.ESTIMATE, listOf(TimingSourceReference(sourceId, sourceUrl)), explanation, recordedAt = Instant.ofEpochMilli(fetchedAtMillis))
        } else null
        return WalkingRoute(WalkingLeg(seconds, meters, provenance), geometry)
    }

    private fun file(id: String) = File(directory, "$id.json")
    private fun deleteFile(id: String) {
        val item = file(id)
        if (item.exists() && !item.delete()) throw IOException("Cannot delete walking path")
    }
    private fun publish() {
        val entries = paths.values.sortedByDescending { it.fetchedAtMillis }
        mutableState.value = WalkingCacheState(entries, entries.sumOf { it.byteCount })
    }

    companion object {
        @Volatile private var instance: WalkingPathCache? = null
        fun get(context: Context): WalkingPathCache = instance ?: synchronized(this) {
            instance ?: WalkingPathCache(File(context.applicationContext.noBackupFilesDir, "walking_paths")).also { instance = it }
        }
    }
}

/** Exact coordinates, direction and provider are part of the cache key. */
internal class PersistentWalkingProvider(
    private val delegate: WalkingProvider,
    private val cache: WalkingPathCache,
    private val provider: String,
) : WalkingProvider by delegate {
    override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
        val lookup = try { cache.lookup(provider, source, target) } catch (_: IOException) { null }
        lookup?.route?.let { return WalkingRouteResult.Success(it) }
        val result = delegate.route(source, target)
        currentCoroutineContext().ensureActive()
        if (result is WalkingRouteResult.Success && lookup != null) {
            try { cache.putIfUnchanged(provider, source, target, result.route, lookup.revision) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: IOException) { /* Routing remains available if local storage fails. */ }
        }
        return result
    }
}
