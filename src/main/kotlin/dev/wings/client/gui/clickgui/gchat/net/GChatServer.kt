package dev.wings.client.gui.clickgui.gchat.net

import java.net.URI
import java.net.http.HttpClient
import java.time.Duration
import java.util.concurrent.Executors

// Where the chat server is, and the HTTP client used to reach it.
object GChatServer {
    private const val DEFAULT_BASE_URL = "https://global-chat.comical123a.workers.dev"
    const val MAX_RESPONSE_LENGTH = 512 * 1024

    val baseUrl = (System.getProperty("wing.gchat.url") ?: DEFAULT_BASE_URL).trimEnd('/')
    val realtimeUrl = buildRealtimeUrl(baseUrl)

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Wing Global Chat").apply { isDaemon = true }
    }

    val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .executor(executor)
        .build()

    // Passwords may only travel over HTTPS, or to a server on this computer.
    fun isSecure(): Boolean {
        val uri = runCatching { URI.create(baseUrl) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) ||
            uri.host == "localhost" || uri.host == "127.0.0.1"
    }

    private fun buildRealtimeUrl(base: String): String? {
        val lower = base.lowercase()
        return when {
            lower.startsWith("https://") -> "wss://" + base.substring(8) + "/api/ws"
            lower.startsWith("http://") -> "ws://" + base.substring(7) + "/api/ws"
            lower.startsWith("wss://") -> "wss://" + base.substring(6) + "/api/ws"
            lower.startsWith("ws://") -> "ws://" + base.substring(5) + "/api/ws"
            else -> null
        }
    }
}
