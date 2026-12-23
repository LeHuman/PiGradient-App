package com.example.data.network

import com.example.data.model.HistoryPoint
import com.example.data.model.LivePayload
import com.example.data.model.SystemStatus
import com.example.data.model.WidgetPayload
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class SseStreamEvent {
    data object Connected : SseStreamEvent()
    data class Reading(val payload: LivePayload) : SseStreamEvent()
    data class Error(val message: String) : SseStreamEvent()
}

class PiGradientApi {

    suspend fun fetchSystemStatus(baseUrl: String): Result<SystemStatus> = withContext(Dispatchers.IO) {
        executeGet(baseUrl, "/api/v1/system") { body ->
            systemAdapter.fromJson(body) ?: throw IOException("Invalid /api/v1/system response")
        }
    }

    suspend fun fetchWidget(baseUrl: String): Result<WidgetPayload> = withContext(Dispatchers.IO) {
        executeGet(baseUrl, "/api/v1/widget") { body ->
            widgetAdapter.fromJson(body) ?: throw IOException("Invalid /api/v1/widget response")
        }
    }

    suspend fun fetchLive(baseUrl: String): Result<LivePayload> = withContext(Dispatchers.IO) {
        executeGet(baseUrl, "/api/v1/live") { body ->
            liveAdapter.fromJson(body) ?: throw IOException("Invalid /api/v1/live response")
        }
    }

    suspend fun fetchHistory(
        baseUrl: String,
        startSec: Long,
        endSec: Long,
        intervalSec: Long,
    ): Result<List<HistoryPoint>> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeGatewayUrl(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid gateway URL"))
        val url = "$cleanBase/api/v1/history".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("start", startSec.toString())
            ?.addQueryParameter("end", endSec.toString())
            ?.addQueryParameter("interval", intervalSec.toString())
            ?.build()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid history URL"))

        runCatching {
            val request = Request.Builder().url(url).get().build()
            historyClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} from /api/v1/history")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) emptyList() else (historyAdapter.fromJson(body) ?: emptyList())
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    fun streamLiveEvents(baseUrl: String): Flow<SseStreamEvent> {
        return callbackFlow {
            val cleanBase = normalizeGatewayUrl(baseUrl)
            if (cleanBase == null) {
                trySend(SseStreamEvent.Error("Invalid gateway URL"))
                close()
                return@callbackFlow
            }

            val request = Request.Builder()
                .url("$cleanBase/api/v1/stream")
                .header("Accept", "text/event-stream")
                .build()

            val listener = object : EventSourceListener() {
                override fun onOpen(eventSource: EventSource, response: Response) {
                    trySend(SseStreamEvent.Connected)
                }

                override fun onEvent(
                    eventSource: EventSource,
                    id: String?,
                    type: String?,
                    data: String,
                ) {
                    val payload = runCatching { liveAdapter.fromJson(data) }.getOrNull()
                    if (payload != null) {
                        trySend(SseStreamEvent.Reading(payload))
                    }
                }

                override fun onClosed(eventSource: EventSource) {
                    trySend(SseStreamEvent.Error("Stream closed"))
                    close()
                }

                override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                    val msg = when {
                        response != null -> "HTTP ${response.code}"
                        t != null -> t.localizedMessage ?: "Connection failed"
                        else -> "Stream disconnected"
                    }
                    trySend(SseStreamEvent.Error(msg))
                    close()
                }
            }

            val eventSource = EventSources.createFactory(sseClient).newEventSource(request, listener)
            awaitClose {
                eventSource.cancel()
            }
        }
    }

    private inline fun <T> executeGet(
        baseUrl: String,
        path: String,
        parser: (String) -> T,
    ): Result<T> {
        val cleanBase = normalizeGatewayUrl(baseUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// gateway URL"))

        return runCatching {
            val request = Request.Builder()
                .url("$cleanBase$path")
                .get()
                .build()
            restClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Gateway returned HTTP ${response.code} on $path")
                }
                val body = response.body?.string()
                    ?: throw IOException("Empty response body from $path")
                parser(body)
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    companion object {
        /** A half-open SSE socket that stops delivering readings for this long must reconnect. */
        const val SSE_IDLE_TIMEOUT_MS = 40_000L

        private val moshi: Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        private val widgetAdapter = moshi.adapter(WidgetPayload::class.java)
        private val liveAdapter = moshi.adapter(LivePayload::class.java)
        private val systemAdapter = moshi.adapter(SystemStatus::class.java)
        private val historyAdapter = moshi.adapter<List<HistoryPoint>>(
            Types.newParameterizedType(List::class.java, HistoryPoint::class.java),
        )

        private val restClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .writeTimeout(2500, TimeUnit.MILLISECONDS)
            .build()

        private val historyClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(8000, TimeUnit.MILLISECONDS)
            .writeTimeout(2500, TimeUnit.MILLISECONDS)
            .build()

        private val sseClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun normalizeGatewayUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return null
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
            val parsed = withScheme.toHttpUrlOrNull() ?: return null
            if (parsed.host.isBlank()) return null
            return withScheme.trimEnd('/')
        }
    }
}
