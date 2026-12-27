package dev.wings.client.gui.clickgui.gchat.chat

import dev.wings.client.gui.clickgui.gchat.model.GChatMessage
import dev.wings.client.gui.clickgui.gchat.net.GChatServer
import dev.wings.client.gui.clickgui.gchat.net.GChatSocket

// Keeps the live socket open, and polls while it is down.
class GChatConnection(
    private val store: GChatMessageStore,
    private val history: GChatHistoryFetcher
) {
    private val lock = Any()
    private val socketListener = object : GChatSocket.Listener {
        override fun onSocketOpen(socket: GChatSocket) {
            handleSocketOpen(socket)
        }

        override fun onSocketMessage(socket: GChatSocket, message: GChatMessage) {
            handleSocketMessage(socket, message)
        }

        override fun onSocketPong(socket: GChatSocket) {
            handleSocketPong(socket)
        }

        override fun onSocketClosed(socket: GChatSocket) {
            handleSocketClosed(socket)
        }
    }

    private var active = false
    private var socket: GChatSocket? = null
    private var realtimeConnected = false
    private var socketOpenedAt = 0L
    private var lastPongAt = 0L
    private var pingAwaitingSince = 0L
    private var nextConnectAt = 0L
    private var reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
    private var historySyncNeeded = false
    private var pollInFlight = false
    private var nextPollAt = 0L

    fun activate() {
        synchronized(lock) {
            if (active) {
                return
            }
            active = true
            GChatStatus.clearError()
            historySyncNeeded = true
            nextPollAt = 0L
            nextConnectAt = 0L
            reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
        }
        tick()
    }

    fun deactivate() {
        var socketToClose: GChatSocket? = null
        synchronized(lock) {
            if (!active) {
                return
            }
            active = false
            socketToClose = socket
            socket = null
            realtimeConnected = false
            socketOpenedAt = 0L
            lastPongAt = 0L
            pingAwaitingSince = 0L
            historySyncNeeded = false
        }
        socketToClose?.close()
    }

    fun tick() {
        val now = System.currentTimeMillis()
        var socketToConnect: GChatSocket? = null
        var socketToPing: GChatSocket? = null
        var socketToClose: GChatSocket? = null
        var afterToFetch: Long? = null
        synchronized(lock) {
            if (!active) {
                return
            }

            if (realtimeConnected) {
                if (pingAwaitingSince != 0L && now - pingAwaitingSince >= PONG_TIMEOUT_MS) {
                    val deadSocket = socket
                    if (deadSocket != null) {
                        markSocketClosedLocked(deadSocket)
                        socketToClose = deadSocket
                    }
                } else if (pingAwaitingSince == 0L && now - lastPongAt >= HEARTBEAT_INTERVAL_MS) {
                    val currentSocket = socket
                    if (currentSocket != null) {
                        pingAwaitingSince = now
                        socketToPing = currentSocket
                    }
                } else if (now - socketOpenedAt >= STABLE_CONNECTION_MS) {
                    reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
                }
            }

            val url = GChatServer.realtimeUrl
            if (socket == null && url != null && now >= nextConnectAt) {
                val created = GChatSocket(GChatServer.httpClient, url, socketListener)
                socket = created
                socketToConnect = created
            }

            if (!pollInFlight && now >= nextPollAt && (historySyncNeeded || !realtimeConnected)) {
                pollInFlight = true
                historySyncNeeded = false
                afterToFetch = store.lastId
            }
        }

        socketToClose?.close()
        socketToPing?.let { pingSocket ->
            if (!pingSocket.sendPing()) {
                handleSocketClosed(pingSocket)
                pingSocket.close()
            }
        }
        socketToConnect?.connect()
        afterToFetch?.let { history.fetch(it, ::finishPoll) }
    }

    private fun handleSocketOpen(openSocket: GChatSocket) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (!active || socket !== openSocket) {
                return
            }
            realtimeConnected = true
            socketOpenedAt = now
            lastPongAt = now
            pingAwaitingSince = 0L
            historySyncNeeded = true
            nextPollAt = 0L
        }
        tick()
    }

    private fun handleSocketPong(openSocket: GChatSocket) {
        synchronized(lock) {
            if (!active || socket !== openSocket) {
                return
            }
            lastPongAt = System.currentTimeMillis()
            pingAwaitingSince = 0L
        }
    }

    private fun handleSocketMessage(openSocket: GChatSocket, message: GChatMessage) {
        val current = synchronized(lock) {
            active && socket === openSocket
        }
        if (!current) {
            return
        }
        store.sync(listOf(message))
        GChatStatus.succeed()
    }

    private fun handleSocketClosed(closedSocket: GChatSocket) {
        synchronized(lock) {
            markSocketClosedLocked(closedSocket)
        }
    }

    private fun markSocketClosedLocked(closedSocket: GChatSocket) {
        if (socket !== closedSocket) {
            return
        }
        val now = System.currentTimeMillis()
        socket = null
        if (realtimeConnected && now - socketOpenedAt >= STABLE_CONNECTION_MS) {
            reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
        }
        realtimeConnected = false
        socketOpenedAt = 0L
        lastPongAt = 0L
        pingAwaitingSince = 0L
        nextConnectAt = now + reconnectDelayMs
        reconnectDelayMs = minOf(reconnectDelayMs * 2, MAX_RECONNECT_DELAY_MS)
    }

    private fun finishPoll(failure: String?) {
        synchronized(lock) {
            pollInFlight = false
            if (!active) {
                return
            }
            val now = System.currentTimeMillis()
            if (failure != null) {
                GChatStatus.fail(failure)
                historySyncNeeded = true
                nextPollAt = now + FALLBACK_POLL_INTERVAL_MS
            } else {
                GChatStatus.succeed()
                nextPollAt = if (historySyncNeeded) 0L else now + FALLBACK_POLL_INTERVAL_MS
            }
        }
    }

    private companion object {
        private const val FALLBACK_POLL_INTERVAL_MS = 5_000L
        private const val INITIAL_RECONNECT_DELAY_MS = 1_000L
        private const val MAX_RECONNECT_DELAY_MS = 30_000L
        private const val STABLE_CONNECTION_MS = 10_000L
        private const val HEARTBEAT_INTERVAL_MS = 25_000L
        private const val PONG_TIMEOUT_MS = 10_000L
    }
}
