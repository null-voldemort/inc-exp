package com.example.core.network

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.SseEventPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages the foreground-only SSE `/api/events` stream matching `server/api.ts`:
 * - Opens ONLY when app is foreground + authenticated + online.
 * - Closes cleanly in `onStop()` or on logout/401/503 to stay within server's max 6 streams/user.
 * - Reconnects with capped exponential backoff on transient drops.
 */
class SseEventManager(
    private val sseOkHttpClient: OkHttpClient,
    private val baseUrlProvider: () -> String,
    private val onUnauthorized: () -> Unit = {},
) : DefaultLifecycleObserver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _events = MutableSharedFlow<SseEventPayload>(extraBufferCapacity = 64)
    val events: SharedFlow<SseEventPayload> = _events.asSharedFlow()

    private val isForeground = AtomicBoolean(false)
    private val isAuthenticated = AtomicBoolean(false)
    private val isOnline = AtomicBoolean(true)
    private val isMaintenance = AtomicBoolean(false)

    private val retryAttempt = AtomicInteger(0)

    @Volatile
    private var activeSource: EventSource? = null

    @Volatile
    private var reconnectJob: Job? = null

    override fun onStart(owner: LifecycleOwner) {
        isForeground.set(true)
        syncConnectionState()
    }

    override fun onStop(owner: LifecycleOwner) {
        isForeground.set(false)
        closeStream()
    }

    fun setAuthenticated(authenticated: Boolean) {
        isAuthenticated.set(authenticated)
        if (!authenticated) {
            retryAttempt.set(0)
            closeStream()
        } else {
            syncConnectionState()
        }
    }

    fun setOnline(online: Boolean) {
        isOnline.set(online)
        if (!online) {
            closeStream()
        } else {
            retryAttempt.set(0)
            syncConnectionState()
        }
    }

    fun setMaintenance(maintenance: Boolean) {
        isMaintenance.set(maintenance)
        if (maintenance) {
            closeStream()
        } else {
            syncConnectionState()
        }
    }

    fun forceDisconnect() {
        closeStream()
    }

    internal fun parseEventData(rawData: String): SseEventPayload? = runCatching {
        json.decodeFromString<SseEventPayload>(rawData)
    }.getOrNull()

    private fun shouldConnect(): Boolean =
        isForeground.get() &&
            isAuthenticated.get() &&
            isOnline.get() &&
            !isMaintenance.get() &&
            baseUrlProvider().isNotBlank()

    @Synchronized
    private fun syncConnectionState() {
        if (!shouldConnect()) {
            closeStream()
            return
        }
        if (activeSource != null) return
        openStream()
    }

    @Synchronized
    private fun openStream() {
        if (!shouldConnect() || activeSource != null) return
        reconnectJob?.cancel()
        val req = Request.Builder()
            .url("${NetworkFactory.PLACEHOLDER_BASE_URL}events")
            .header("Accept", "text/event-stream")
            .build()
        val factory = EventSources.createFactory(sseOkHttpClient)
        activeSource = factory.newEventSource(
            req,
            object : EventSourceListener() {
                override fun onOpen(eventSource: EventSource, response: Response) {
                    retryAttempt.set(0)
                }

                override fun onEvent(
                    eventSource: EventSource,
                    id: String?,
                    type: String?,
                    data: String,
                ) {
                    val parsed = parseEventData(data) ?: SseEventPayload(type = type ?: "unknown")
                    _events.tryEmit(parsed)
                }

                override fun onClosed(eventSource: EventSource) {
                    clearSourceIfMatch(eventSource)
                    scheduleReconnect()
                }

                override fun onFailure(
                    eventSource: EventSource,
                    t: Throwable?,
                    response: Response?,
                ) {
                    clearSourceIfMatch(eventSource)
                    val code = response?.code
                    if (code == 401) {
                        onUnauthorized()
                        return
                    }
                    if (code == 503) {
                        isMaintenance.set(true)
                        return
                    }
                    scheduleReconnect()
                }
            },
        )
    }

    @Synchronized
    private fun clearSourceIfMatch(eventSource: EventSource) {
        if (activeSource === eventSource) {
            activeSource = null
        }
    }

    private fun scheduleReconnect() {
        if (!shouldConnect()) return
        reconnectJob?.cancel()
        val attempt = retryAttempt.getAndIncrement().coerceAtMost(5)
        val delayMs = (1_000L shl attempt).coerceAtMost(30_000L)
        reconnectJob = scope.launch {
            delay(delayMs)
            syncConnectionState()
        }
    }

    @Synchronized
    private fun closeStream() {
        reconnectJob?.cancel()
        reconnectJob = null
        activeSource?.cancel()
        activeSource = null
    }
}
