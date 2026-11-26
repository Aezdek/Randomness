package xyz.aezdek.famloc.service

import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import xyz.aezdek.famloc.data.Credentials
import xyz.aezdek.famloc.net.SocketMessage
import kotlin.math.min
import kotlin.random.Random

/**
 * Holds one idle WebSocket to the homelab and answers locate requests on it.
 * All state changes run on [scope]'s (main) dispatcher; OkHttp callbacks only post to it.
 */
class SocketClient(
    private val http: OkHttpClient,
    private val json: Json,
    private val scope: CoroutineScope,
    private val wakeLock: PowerManager.WakeLock,
    private val answer: suspend (req: String) -> String?,
) {
    private val _state = MutableStateFlow<SocketState>(SocketState.Stopped)
    val state: StateFlow<SocketState> = _state.asStateFlow()

    private var credentials: Credentials? = null
    private var socket: WebSocket? = null
    private var retry: Job? = null
    private var attempt = 0

    fun start(c: Credentials) {
        if (credentials == c && _state.value != SocketState.Stopped) return
        credentials = c
        attempt = 0
        connect()
    }

    fun stop() {
        credentials = null
        retry?.cancel()
        socket?.close(1000, null)
        socket = null
        _state.value = SocketState.Stopped
    }

    /** Called when the network comes back so we don't sit out the rest of a backoff. */
    fun nudge() {
        if (credentials != null && _state.value is SocketState.Waiting) {
            attempt = 0
            connect()
        }
    }

    private fun connect() {
        val c = credentials ?: return
        retry?.cancel()
        socket?.cancel()
        _state.value = SocketState.Connecting
        val request = Request.Builder()
            .url(c.server.trimEnd('/') + "/ws")
            .header("Authorization", "Bearer ${c.token}")
            .build()
        socket = http.newWebSocket(request, Listener())
    }

    private fun onDropped(ws: WebSocket, code: Int?) {
        if (ws !== socket) return
        socket = null
        if (credentials == null) return
        if (code == 401 || code == 403) {
            _state.value = SocketState.Revoked
            return
        }
        val wait = min(MAX_BACKOFF_MS, BASE_BACKOFF_MS shl min(attempt, 8)) + Random.nextLong(1_000)
        attempt++
        _state.value = SocketState.Waiting(System.currentTimeMillis() + wait)
        retry = scope.launch {
            delay(wait)
            connect()
        }
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            scope.launch {
                if (webSocket !== socket) return@launch
                attempt = 0
                _state.value = SocketState.Connected
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val msg = runCatching { json.decodeFromString<SocketMessage>(text) }.getOrNull() ?: return
            val req = msg.req ?: return
            if (msg.t != "locate") return
            // Grab the CPU before anything else: this may be the packet that woke the phone from Doze.
            wakeLock.acquire(WAKE_MS)
            scope.launch {
                try {
                    val blob = answer(req) ?: return@launch
                    webSocket.send(json.encodeToString(SocketMessage(t = "loc", req = req, blob = blob)))
                } finally {
                    if (wakeLock.isHeld) wakeLock.release()
                }
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            scope.launch { onDropped(webSocket, null) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val code = response?.code
            response?.close()
            scope.launch { onDropped(webSocket, code) }
        }
    }

    private companion object {
        const val BASE_BACKOFF_MS = 2_000L
        const val MAX_BACKOFF_MS = 5 * 60_000L
        const val WAKE_MS = 30_000L
    }
}
