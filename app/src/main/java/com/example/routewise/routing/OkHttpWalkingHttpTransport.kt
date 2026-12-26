package com.example.routewise.routing

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Cancels the underlying call when its coroutine is cancelled and bounds decoded response bytes. */
class OkHttpWalkingHttpTransport internal constructor(
    private val newCall: (WalkingHttpRequest) -> Call,
) : WalkingHttpTransport {
    constructor() : this({ request ->
        val client = sharedClient.newBuilder()
            .connectTimeout(request.timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(request.timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(request.timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .build()
        val builder = Request.Builder().url(request.url)
        request.headers.forEach { (name, value) -> builder.header(name, value) }
        when (request.method) {
            WalkingHttpMethod.GET -> builder.get()
            WalkingHttpMethod.POST -> builder.post(request.body.toRequestBody())
        }
        client.newCall(builder.build())
    })

    override suspend fun execute(request: WalkingHttpRequest): WalkingHttpResponse =
        suspendCancellableCoroutine { continuation ->
            val call = newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    continuation.resumeWithException(error)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            val output = ByteArrayOutputStream()
                            response.body?.byteStream()?.use { input ->
                                val buffer = ByteArray(8192)
                                var total = 0
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    if (count > request.maxResponseBytes - total) throw WalkingResponseTooLargeException()
                                    output.write(buffer, 0, count)
                                    total += count
                                }
                            }
                            val headers = response.headers.names().associateWith { response.header(it).orEmpty() }
                                .filterKeys { !it.equals(ORIGINAL_RETRY_AFTER, ignoreCase = true) }.toMutableMap()
                            response.header(ORIGINAL_RETRY_AFTER)?.let { original ->
                                headers.keys.firstOrNull { it.equals("Retry-After", ignoreCase = true) }?.let(headers::remove)
                                headers["Retry-After"] = original
                            }
                            WalkingHttpResponse(
                                response.code,
                                headers,
                                output.toString(Charsets.UTF_8.name()),
                            )
                        }
                        continuation.resume(result)
                    } catch (error: Exception) {
                        continuation.resumeWithException(error)
                    }
                }
            })
        }

    private companion object {
        const val ORIGINAL_RETRY_AFTER = "X-RouteWise-Original-Retry-After"
        val sharedClient = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            // OkHttp otherwise retries HTTP 503 with Retry-After: 0 even with connection retries disabled.
            .addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                val builder = response.newBuilder().removeHeader(ORIGINAL_RETRY_AFTER)
                val retryAfter = response.header("Retry-After")?.trim()
                if (response.code == 503 && retryAfter != null && retryAfter.toIntOrNull() == 0) {
                    builder.header(ORIGINAL_RETRY_AFTER, retryAfter).header("Retry-After", "1")
                }
                builder.build()
            }
            .build()
    }
}
