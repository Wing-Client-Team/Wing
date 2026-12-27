package dev.wings.client.gui.clickgui.gchat.net

import dev.wings.client.gui.clickgui.gchat.model.GChatMessage
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.time.Duration
import java.util.concurrent.CompletionStage
import java.util.concurrent.atomic.AtomicBoolean

class GChatSocket(
    private val httpClient: HttpClient,
    private val url: String,
    private val listener: Listener
) {
    interface Listener {
        fun onSocketOpen(socket: GChatSocket)
        fun onSocketMessage(socket: GChatSocket, message: GChatMessage)
        fun onSocketPong(socket: GChatSocket)
        fun onSocketClosed(socket: GChatSocket)
    }

    private val lock = Any()
    private val finished = AtomicBoolean(false)
    private val frame = StringBuilder()
    private var webSocket: WebSocket? = null
    private var closing = false

    fun connect() {
        val uri = try {
            URI.create(url)
        } catch (exception: Exception) {
            finish()
            return
        }

        val socketListener = object : WebSocket.Listener {
            override fun onOpen(socket: WebSocket) {
                var shouldClose: Boolean
                synchronized(lock) {
                    webSocket = socket
                    shouldClose = closing || finished.get()
                }
                if (shouldClose) {
                    abortQuietly(socket)
                    return
                }
                listener.onSocketOpen(this@GChatSocket)
                requestMore(socket)
            }

            override fun onText(
                socket: WebSocket,
                data: CharSequence,
                last: Boolean
            ): CompletionStage<*>? {
                var message: GChatMessage? = null
                var tooLarge = false
                synchronized(lock) {
                    if (closing || finished.get()) {
                        return null
                    }
                    if (frame.length + data.length > GChatProtocol.MAX_REALTIME_FRAME_LENGTH) {
                        frame.setLength(0)
                        tooLarge = true
                    } else {
                        frame.append(data)
                        if (last) {
                            val text = frame.toString()
                            frame.setLength(0)
                            message = GChatProtocol.parseRealtimeMessage(text)
                        }
                    }
                }
                if (tooLarge) {
                    abortWithProtocolError()
                    return null
                }
                val parsed = message
                if (parsed != null) {
                    listener.onSocketMessage(this@GChatSocket, parsed)
                }
                requestMore(socket)
                return null
            }

            override fun onBinary(
                socket: WebSocket,
                data: ByteBuffer,
                last: Boolean
            ): CompletionStage<*>? {
                abortWithProtocolError()
                return null
            }

            override fun onPing(socket: WebSocket, message: ByteBuffer): CompletionStage<*>? {
                requestMore(socket)
                return null
            }

            override fun onPong(socket: WebSocket, message: ByteBuffer): CompletionStage<*>? {
                listener.onSocketPong(this@GChatSocket)
                requestMore(socket)
                return null
            }

            override fun onClose(
                socket: WebSocket,
                statusCode: Int,
                reason: String
            ): CompletionStage<*>? {
                finish()
                return null
            }

            override fun onError(socket: WebSocket, error: Throwable) {
                finish()
            }
        }

        val future = try {
            httpClient.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(uri, socketListener)
        } catch (exception: Exception) {
            finish()
            return
        }

        future.whenComplete { socket, error ->
            if (error != null || socket == null) {
                finish()
                return@whenComplete
            }
            var shouldClose: Boolean
            synchronized(lock) {
                webSocket = socket
                shouldClose = closing || finished.get()
            }
            if (shouldClose) {
                abortQuietly(socket)
            }
        }
    }

    fun sendPing(): Boolean {
        var socket: WebSocket? = null
        synchronized(lock) {
            if (closing || finished.get()) {
                return false
            }
            socket = webSocket
        }
        val openSocket = socket ?: return false
        return try {
            openSocket.sendPing(ByteBuffer.allocate(0)).whenComplete { _, error ->
                if (error != null) {
                    finish()
                }
            }
            true
        } catch (exception: Exception) {
            finish()
            false
        }
    }

    fun close() {
        var socket: WebSocket? = null
        synchronized(lock) {
            closing = true
            finished.set(true)
            frame.setLength(0)
            socket = webSocket
        }
        val openSocket = socket ?: return
        try {
            openSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Closed")
        } catch (exception: Exception) {
            abortQuietly(openSocket)
        }
    }

    private fun abortWithProtocolError() {
        var socket: WebSocket? = null
        synchronized(lock) {
            if (closing) {
                return
            }
            closing = true
            frame.setLength(0)
            socket = webSocket
        }
        socket?.let(::abortQuietly)
        finish()
    }

    private fun requestMore(socket: WebSocket) {
        val canRequest = synchronized(lock) { !closing && !finished.get() }
        if (!canRequest) {
            return
        }
        try {
            socket.request(1)
        } catch (exception: Exception) {
            // The socket closed between the state check and the request.
        }
    }

    private fun finish() {
        if (!finished.compareAndSet(false, true)) {
            return
        }
        listener.onSocketClosed(this)
    }

    private fun abortQuietly(socket: WebSocket) {
        try {
            socket.abort()
        } catch (exception: Exception) {
            // Socket already closed.
        }
    }
}
