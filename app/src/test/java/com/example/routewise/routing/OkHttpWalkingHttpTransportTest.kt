package com.example.routewise.routing

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OkHttpWalkingHttpTransportTest {
    private class FakeCall : Call {
        private val request = Request.Builder().url("https://example.test/").build()
        val enqueued = CompletableDeferred<Unit>()
        lateinit var callback: Callback
        var cancelled = false
        override fun request(): Request = request
        override fun execute(): Response = error("Unexpected synchronous call")
        override fun enqueue(responseCallback: Callback) { callback = responseCallback; enqueued.complete(Unit) }
        override fun cancel() { cancelled = true }
        override fun isExecuted() = enqueued.isCompleted
        override fun isCanceled() = cancelled
        override fun timeout() = Timeout()
        public override fun clone(): Call = FakeCall()
        fun respond(body: String, status: Int = 200) {
            callback.onResponse(this, Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(status).message("test").header("Retry-After", "2").body(body.toResponseBody()).build())
        }
    }

    private fun request(limit: Int = 1024) = WalkingHttpRequest(
        url = "https://example.test/", headers = emptyMap(), body = "", timeoutMillis = 1000,
        maxResponseBytes = limit, method = WalkingHttpMethod.GET,
    )

    @Test fun cancellationCancelsUnderlyingCall() = runBlocking {
        val call = FakeCall()
        val pending = async { OkHttpWalkingHttpTransport { call }.execute(request()) }
        call.enqueued.await()
        pending.cancel()
        pending.join()
        assertTrue(call.cancelled)
        call.callback.onFailure(call, IOException("cancelled"))
        assertTrue(pending.isCancelled)
    }

    @Test fun readsResponseAndHeaders() = runBlocking {
        val call = FakeCall()
        val pending = async { OkHttpWalkingHttpTransport { call }.execute(request()) }
        call.enqueued.await()
        call.respond("route", 429)
        val result = pending.await()
        assertEquals(429, result.statusCode)
        assertEquals("route", result.body)
        assertEquals("2", result.headers["Retry-After"])
    }

    @Test fun rejectsOversizedResponse() = runBlocking {
        val call = FakeCall()
        val pending = async { runCatching { OkHttpWalkingHttpTransport { call }.execute(request(4)) } }
        call.enqueued.await()
        call.respond("12345")
        assertTrue(pending.await().exceptionOrNull() is WalkingResponseTooLargeException)
    }

    @Test fun realHttpCallDoesNotRetry503WithZeroRetryAfter() = runBlocking {
        for (retryAfter in listOf("0", "00")) {
            ServerSocket(0, 2, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 1_000
                val executor = Executors.newSingleThreadExecutor()
                try {
                    val receivedExtraRequest = executor.submit<Boolean> {
                        fun respond() {
                            server.accept().use { socket ->
                                socket.soTimeout = 2_000
                                val input = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                                while (true) {
                                    val line = input.readLine() ?: break
                                    if (line.isEmpty()) break
                                }
                                val response = "HTTP/1.1 503 Service Unavailable\r\n" +
                                    "Retry-After: $retryAfter\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                socket.getOutputStream().write(response.toByteArray(Charsets.US_ASCII))
                                socket.getOutputStream().flush()
                            }
                        }
                        respond()
                        try {
                            respond()
                            true
                        } catch (_: SocketTimeoutException) {
                            false
                        }
                    }
                    val result = OkHttpWalkingHttpTransport().execute(
                        request().copy(url = "http://127.0.0.1:${server.localPort}/", timeoutMillis = 2_000),
                    )
                    assertEquals(503, result.statusCode)
                    assertEquals(retryAfter, result.headers["Retry-After"])
                    assertEquals(false, receivedExtraRequest.get(5, TimeUnit.SECONDS))
                } finally {
                    executor.shutdownNow()
                }
            }
        }
    }
}
