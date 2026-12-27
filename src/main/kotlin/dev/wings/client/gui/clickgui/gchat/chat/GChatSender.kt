package dev.wings.client.gui.clickgui.gchat.chat

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.wings.client.gui.clickgui.gchat.account.GChatSessionStore
import dev.wings.client.gui.clickgui.gchat.net.GChatProtocol
import dev.wings.client.gui.clickgui.gchat.net.GChatServer
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Posts messages, and keeps a rejected one so it can be put back in the input box.
class GChatSender(private val store: GChatMessageStore) {
    private var rejectedDraft: String? = null

    @Synchronized
    fun consumeRejectedDraftFor(input: String): String? {
        val draft = rejectedDraft
        rejectedDraft = null
        return if (input.isEmpty()) draft else null
    }

    @Synchronized
    private fun keepDraft(draft: String) {
        rejectedDraft = draft
    }

    fun send(username: String, message: String): Boolean {
        if (GChatRateLimit.remainingSeconds() > 0) {
            return false
        }

        val cleanUsername = GChatProtocol.sanitizeUsername(username)
        val cleanMessage = GChatProtocol.sanitizeMessage(message)
        if (cleanUsername == null || cleanMessage == null) {
            GChatStatus.fail("Message contains invalid characters or is too long.")
            return false
        }

        val token = GChatSessionStore.token(cleanUsername, GChatServer.baseUrl)
        if (token == null) {
            GChatStatus.showNotice("Type /register <password> or /login <password>")
            return false
        }

        val payload = JsonObject().apply {
            addProperty("message", cleanMessage)
        }.toString()

        val request = try {
            HttpRequest.newBuilder(URI.create("${GChatServer.baseUrl}/api/messages"))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $token")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build()
        } catch (exception: IllegalArgumentException) {
            GChatStatus.fail("Invalid global chat server URL.")
            return false
        }

        try {
            GChatServer.httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete { response, throwable ->
                    if (throwable != null) {
                        GChatStatus.fail("Unable to send message.")
                        return@whenComplete
                    }

                    val body = response.body() ?: ""
                    if (response.statusCode() == 429) {
                        GChatRateLimit.apply(response, body)
                        keepDraft(cleanMessage)
                        return@whenComplete
                    }
                    if (response.statusCode() == 401) {
                        GChatSessionStore.clear()
                        keepDraft(cleanMessage)
                        GChatStatus.showNotice("Please /login <password> again.")
                        return@whenComplete
                    }
                    if (response.statusCode() !in 200..299) {
                        GChatStatus.fail(
                            GChatProtocol.readError(body)
                                ?: "Failed to send message (${response.statusCode()})."
                        )
                        return@whenComplete
                    }

                    try {
                        if (body.length > GChatServer.MAX_RESPONSE_LENGTH) {
                            GChatStatus.fail("Global chat response is too large.")
                            return@whenComplete
                        }
                        val root = JsonParser.parseString(body).asJsonObject
                        val obj = root.getAsJsonObject("message")
                        val created = obj?.let(GChatProtocol::parseMessage)
                        if (created == null) {
                            GChatStatus.fail("Invalid response from global chat.")
                            return@whenComplete
                        }
                        store.add(listOf(created))
                        GChatStatus.succeed()
                    } catch (exception: Exception) {
                        GChatStatus.fail("Invalid response from global chat.")
                    }
                }
        } catch (exception: Exception) {
            GChatStatus.fail("Unable to send message.")
            return false
        }
        return true
    }

}
