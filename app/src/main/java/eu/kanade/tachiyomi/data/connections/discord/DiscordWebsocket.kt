// FOX --> Discord Rich Presence, ported from Anikku (Apache-2.0)
// Original library from https://github.com/dead8309/KizzyRPC (Thank you)
package eu.kanade.tachiyomi.data.connections.discord

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import logcat.LogPriority
import logcat.logcat
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

sealed interface DiscordWebSocket : CoroutineScope {
    suspend fun sendActivity(presence: Presence)
    fun close()
}

/**
 * Keeps one connection to the Discord gateway open until [close] is called or Discord refuses it for good.
 *
 * @param onRejected called at most once, from a background thread, with the close code when Discord
 * ends the connection and reconnecting can't help. The instance is closed by then.
 */
open class DiscordWebSocketImpl(
    private val token: String,
    private val onRejected: (code: Int) -> Unit = {},
    private val webSocketFactory: WebSocket.Factory = client,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DiscordWebSocket {

    private val json = Json {
        encodeDefaults = true
        allowStructuredMapKeys = true
        ignoreUnknownKeys = true
    }

    companion object {
        private const val TAG = "DiscordWebSocket"

        private val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

        /** Ends the session right away. With other codes Discord keeps it for a few minutes to be resumed. */
        private const val CLOSE_NORMAL = 1000
        internal const val CLOSE_AUTHENTICATION_FAILED = 4004

        /**
         * Close codes after which Discord doesn't want clients to reconnect: authentication failed,
         * invalid shard, sharding required, invalid API version, invalid intents, disallowed intents.
         */
        private val FATAL_CLOSE_CODES = setOf(CLOSE_AUTHENTICATION_FAILED, 4010, 4011, 4012, 4013, 4014)

        private val RECONNECT_DELAY = 5.seconds
        private val MAX_RECONNECT_DELAY = 60.seconds
    }

    private val request = Request.Builder()
        .url("wss://gateway.discord.gg/?encoding=json&v=10")
        .build()

    override val coroutineContext: CoroutineContext = SupervisorJob() + dispatcher

    /** Guards every field below, OkHttp calls the listeners on its own threads. */
    private val lock = Any()

    /** Once true nothing may be opened, sent or scheduled anymore. */
    private var closed = false

    /** The current connection, null while waiting to reconnect. Callbacks of any other one are ignored. */
    private var webSocket: WebSocket? = null

    /** Whether Discord accepted the token on the current connection. */
    private var connected = false
    private var failedAttempts = 0
    private var heartbeatJob: Job? = null

    /** Sent again after reconnecting, Discord forgets it with the old session. */
    private var lastPresence: Presence? = null

    init {
        connect()
    }

    private fun connect() {
        synchronized(lock) {
            if (closed) return
            webSocket = webSocketFactory.newWebSocket(request, Listener())
        }
    }

    /** Runs [block] only if [webSocket] is still the current connection. */
    private inline fun ifCurrent(webSocket: WebSocket, block: () -> Unit) {
        synchronized(lock) {
            if (!closed && webSocket === this.webSocket) block()
        }
    }

    /** Drops the current connection and opens a new one later. Must be called with [lock] held. */
    private fun scheduleReconnect() {
        webSocket = null
        connected = false
        heartbeatJob?.cancel()

        val reconnectDelay = (RECONNECT_DELAY * (1 shl failedAttempts.coerceAtMost(4)))
            .coerceAtMost(MAX_RECONNECT_DELAY)
        failedAttempts++
        logcat(LogPriority.WARN, TAG) { "Reconnecting to Discord in $reconnectDelay" }
        launch {
            delay(reconnectDelay)
            connect()
        }
    }

    /** Ends this instance for good. Must be called with [lock] held. */
    private fun shutdown() {
        closed = true
        connected = false
        webSocket = null
        lastPresence = null
        // Stops the heartbeat and a pending reconnect
        cancel()
    }

    private fun sendIdentify(webSocket: WebSocket) {
        val response = Identity.Response(
            op = 2,
            d = Identity(
                token = token,
                properties = Identity.Properties(
                    os = "windows",
                    browser = "Chrome",
                    device = "disco",
                ),
                compress = false,
                intents = 0,
            ),
        )
        webSocket.send(json.encodeToString(response))
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            logcat(LogPriority.INFO, TAG) { "Closing Discord WebSocket" }
            if (connected) sendPresence(Presence(status = "offline"))
            // If it's still connecting, OkHttp closes it as soon as it's open
            webSocket?.close(CLOSE_NORMAL, "Interrupt")
            shutdown()
        }
    }

    /** Sends [presence] now, or once connected. Only the latest one is kept while waiting. */
    override suspend fun sendActivity(presence: Presence) {
        synchronized(lock) {
            if (closed) return
            lastPresence = presence
            if (connected) sendPresence(presence)
        }
    }

    /** Must be called with [lock] held. */
    private fun sendPresence(presence: Presence) {
        logcat(LogPriority.INFO, TAG) { "Sending ${OpCode.PRESENCE_UPDATE}" }
        val response = Presence.Response(
            op = OpCode.PRESENCE_UPDATE.value.toLong(),
            d = presence,
        )
        val message = json.encodeToString(response)
        logcat(LogPriority.DEBUG, TAG) { "Sending message: $message" }
        if (webSocket?.send(message) != true) {
            logcat(LogPriority.ERROR, TAG) { "Failed to send ${OpCode.PRESENCE_UPDATE}" }
        }
    }

    inner class Listener : WebSocketListener() {
        private var seq: Int? = null
        private var heartbeatInterval: Long? = null

        /** Every answer to a heartbeat schedules the next one, which replaces this job. */
        private fun scheduleHeartbeat(webSocket: WebSocket, now: Boolean = false) {
            val interval = heartbeatInterval!!
            heartbeatJob?.cancel()
            heartbeatJob = launch {
                if (!now) delay(interval)
                ifCurrent(webSocket) { webSocket.send("{\"op\":1, \"d\":$seq}") }
                delay(interval)
                ifCurrent(webSocket) {
                    // The answer may have arrived while waiting for the lock
                    if (isActive) {
                        logcat(LogPriority.WARN, TAG) { "Discord didn't answer a heartbeat, the connection is dead" }
                        reconnect(webSocket)
                    }
                }
            }
        }

        /** Ends the session and starts a new one later. */
        private fun reconnect(webSocket: WebSocket) {
            webSocket.close(CLOSE_NORMAL, "Reconnect")
            scheduleReconnect()
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val map = json.decodeFromString<Res>(text)
            // Never log the message itself, READY contains the user's account details
            logcat(LogPriority.DEBUG, TAG) { "Message received : op=${map.op}, event=${map.t}" }

            ifCurrent(webSocket) {
                seq = map.s

                when (map.op) {
                    OpCode.HELLO.value -> {
                        heartbeatInterval = map.d.jsonObject["heartbeat_interval"]!!.jsonPrimitive.long
                        scheduleHeartbeat(webSocket)
                        sendIdentify(webSocket)
                    }

                    OpCode.DISPATCH.value -> if (map.t == "READY") {
                        connected = true
                        lastPresence?.let { sendPresence(it) }
                    }

                    OpCode.HEARTBEAT.value -> scheduleHeartbeat(webSocket, now = true)

                    OpCode.HEARTBEAT_ACK.value -> {
                        // Not on READY already: if Discord then closes because of the activity, it would do so
                        // every time, and the delay has to keep growing
                        if (connected) failedAttempts = 0
                        scheduleHeartbeat(webSocket)
                    }

                    OpCode.RECONNECT.value -> reconnect(webSocket)

                    // Also sent when identifying too often, so don't identify again right away
                    OpCode.INVALID_SESSION.value -> reconnect(webSocket)
                }
            }
        }

        /** Discord closed the connection. OkHttp only calls [onClosed] after we close our side too. */
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(CLOSE_NORMAL, null)

            var rejected = false
            ifCurrent(webSocket) {
                logcat(LogPriority.WARN, TAG) { "Discord closed the connection: $code $reason" }
                if (code in FATAL_CLOSE_CODES) {
                    shutdown()
                    rejected = true
                } else {
                    scheduleReconnect()
                }
            }
            // Not under the lock, this is foreign code
            if (rejected) onRejected(code)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            ifCurrent(webSocket) {
                // Not an error, it's also called whenever the device is offline
                logcat(LogPriority.WARN, TAG) { "Discord connection failed: ${t.message}" }
                scheduleReconnect()
            }
        }
    }
}
// FOX <--
