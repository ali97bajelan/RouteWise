package com.example.routewise.routing

import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WalkingPathCacheTest {
    @get:Rule val temporary = TemporaryFolder()
    private val a = Coordinate(35.0, 51.0)
    private val b = Coordinate(35.001, 51.001)
    private val path = WalkingRoute(WalkingLeg(60.0, 90.0), listOf(a, b))

    @Test fun persistsExactDirectionalPathsAndReportsFileBytes() = runBlocking {
        val dir = temporary.newFolder()
        val cache = WalkingPathCache(dir, now = { 1_000L })
        val token = cache.lookup("provider-a", a, b).revision
        cache.putIfUnchanged("provider-a", a, b, path, token)
        assertEquals(1, cache.state.value.paths.size)
        assertEquals(dir.listFiles()!!.sumOf(File::length), cache.state.value.bytes)
        val restored = WalkingPathCache(dir, now = { 2_000L })
        assertEquals(path, restored.lookup("provider-a", a, b).route)
        assertNull(restored.lookup("provider-a", b, a).route)
        assertNull(restored.lookup("provider-b", a, b).route)
        val id = restored.state.value.paths.single().id
        restored.remove(id)
        assertNull(WalkingPathCache(dir).lookup("provider-a", a, b).route)
        assertEquals(0, restored.state.value.bytes)
    }

    @Test fun expiresOldPathsAndEvictsOldestAtCapacity() = runBlocking {
        val dir = temporary.newFolder()
        var now = 1_000L
        val cache = WalkingPathCache(dir, { now }, maxPaths = 2, ttlMillis = 100)
        suspend fun put(target: Coordinate) {
            val token = cache.lookup("provider", a, target).revision
            cache.putIfUnchanged("provider", a, target, path, token)
        }
        val c = Coordinate(35.002, 51.002)
        val d = Coordinate(35.003, 51.003)
        put(b); now += 1; put(c); now += 1; put(d)
        assertEquals(2, cache.state.value.paths.size)
        assertNull(cache.lookup("provider", a, b).route)
        assertTrue(cache.lookup("provider", a, c).route != null)
        now += 100
        cache.refresh()
        assertTrue(cache.state.value.paths.isEmpty())
        assertEquals(0, cache.state.value.bytes)
        assertTrue(dir.listFiles()!!.isEmpty())
    }

    @Test fun clearingDuringFetchPreventsRecreatingDeletedEntries() = runBlocking {
        val cache = WalkingPathCache(temporary.newFolder())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val provider = PersistentWalkingProvider(object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls++
                started.complete(Unit)
                release.await()
                return WalkingRouteResult.Success(path)
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }, cache, "provider")
        val fetch = async(start = CoroutineStart.UNDISPATCHED) { provider.route(a, b) }
        started.await()
        cache.clear()
        release.complete(Unit)
        assertTrue(fetch.await() is WalkingRouteResult.Success)
        assertTrue(cache.state.value.paths.isEmpty())
        provider.route(a, b)
        provider.route(a, b)
        assertEquals(2, calls)
        assertEquals(1, cache.state.value.paths.size)
    }

    @Test fun failedRoutesAreNotCachedAndStorageFailureDoesNotBlockRouting() = runBlocking {
        val cache = WalkingPathCache(temporary.newFolder())
        var calls = 0
        val delegate = object : WalkingProvider {
            override suspend fun route(source: Coordinate, target: Coordinate): WalkingRouteResult {
                calls++
                return if (calls == 1) WalkingRouteResult.Failure(WalkingError.NetworkFailure)
                    else WalkingRouteResult.Success(path)
            }
            override suspend fun matrix(sources: List<Coordinate>, targets: List<Coordinate>) =
                WalkingMatrixResult.Failure(WalkingError.Unsupported)
        }
        val provider = PersistentWalkingProvider(delegate, cache, "provider")
        assertEquals(WalkingRouteResult.Failure(WalkingError.NetworkFailure), provider.route(a, b))
        assertTrue(cache.state.value.paths.isEmpty())
        assertTrue(provider.route(a, b) is WalkingRouteResult.Success)
        assertEquals(1, cache.state.value.paths.size)
        val invalidDirectory = temporary.newFile()
        val unavailable = PersistentWalkingProvider(delegate, WalkingPathCache(invalidDirectory), "provider")
        assertTrue(unavailable.route(a, b) is WalkingRouteResult.Success)
    }

    @Test fun defaultExpiryIsThirtyDays() = runBlocking {
        val dir = temporary.newFolder()
        var now = 1_000L
        val cache = WalkingPathCache(dir, now = { now })
        val token = cache.lookup("provider", a, b).revision
        cache.putIfUnchanged("provider", a, b, path, token)
        now += 30L * 24 * 60 * 60 * 1_000 - 1
        assertTrue(cache.lookup("provider", a, b).route != null)
        now++
        assertNull(cache.lookup("provider", a, b).route)
    }

    @Test fun corruptAndTemporaryFilesAreRemovedOnLoad() = runBlocking {
        val dir = temporary.newFolder()
        File(dir, "broken.json").writeText("{")
        File(dir, "unfinished.tmp").writeText("temporary")
        val cache = WalkingPathCache(dir)
        cache.refresh()
        assertTrue(cache.state.value.paths.isEmpty())
        assertEquals(0, cache.state.value.bytes)
        assertTrue(dir.listFiles()!!.isEmpty())
    }
}
