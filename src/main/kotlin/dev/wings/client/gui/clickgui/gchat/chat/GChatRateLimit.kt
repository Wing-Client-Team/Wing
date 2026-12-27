package dev.wings.client.gui.clickgui.gchat.chat

import com.google.gson.JsonParser
import java.net.http.HttpResponse

// How long the server has asked us to wait before sending again.
object GChatRateLimit {
    private const val DEFAULT_RETRY_AFTER_SECONDS = 60L

    @Volatile
    private var until = 0L

    fun remainingSeconds(): Int {
        val remainingMs = until - System.currentTimeMillis()
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L).toInt() else 0
    }

    fun apply(response: HttpResponse<String>, body: String) {
        val retryAfterSeconds = parseRetryAfterSeconds(response, body)
        until = maxOf(until, System.currentTimeMillis() + retryAfterSeconds * 1000L + 250L)
    }

    private fun parseRetryAfterSeconds(
        response: HttpResponse<String>,
        body: String
    ): Long {
        val header = response.headers().firstValue("Retry-After").orElse(null)
        val fromHeader = header?.trim()?.toLongOrNull()
        if (fromHeader != null) {
            return fromHeader.coerceIn(1L, 3600L)
        }

        val fromBody = runCatching {
            if (body.length > 4096) {
                return@runCatching null
            }
            val element = JsonParser.parseString(body).asJsonObject.get("retryAfter")
            if (element != null && element.isJsonPrimitive && element.asJsonPrimitive.isNumber) {
                element.asLong
            } else {
                null
            }
        }.getOrNull()

        return (fromBody ?: DEFAULT_RETRY_AFTER_SECONDS).coerceIn(1L, 3600L)
    }

}
