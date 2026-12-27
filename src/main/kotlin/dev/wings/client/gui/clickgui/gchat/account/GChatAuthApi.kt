package dev.wings.client.gui.clickgui.gchat.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.wings.client.gui.clickgui.gchat.chat.GChatStatus
import dev.wings.client.gui.clickgui.gchat.net.GChatProtocol
import dev.wings.client.gui.clickgui.gchat.net.GChatServer
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Talks to the server's account endpoints.
object GChatAuthApi {
    fun signIn(action: String, username: String, password: String): Boolean {
        val payload = JsonObject().apply {
            addProperty("username", username)
            addProperty("password", password)
        }
        return postAccount(action, username, payload, null)
    }

    fun changePassword(username: String, oldPassword: String, newPassword: String): Boolean {
        val token = GChatSessionStore.token(username, GChatServer.baseUrl)
        if (token == null) {
            GChatStatus.showNotice("Log in first.")
            return false
        }
        val payload = JsonObject().apply {
            addProperty("password", oldPassword)
            addProperty("newPassword", newPassword)
        }
        return postAccount("password", username, payload, token)
    }

    fun logout(username: String) {
        val token = GChatSessionStore.token(username, GChatServer.baseUrl)
        GChatSessionStore.clear()
        GChatStatus.showNotice("Logged out.")
        if (token == null) {
            return
        }
        runCatching {
            val request = HttpRequest.newBuilder(URI.create("${GChatServer.baseUrl}/api/logout"))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer $token")
                .POST(HttpRequest.BodyPublishers.noBody())
                .build()
            GChatServer.httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
        }
    }

    private fun postAccount(action: String, username: String, payload: JsonObject, session: String?): Boolean {
        if (!GChatServer.isSecure()) {
            GChatStatus.showNotice("Refusing to send a password without HTTPS.")
            return false
        }
        GChatStatus.showNotice("Please wait...")

        return runCatching {
            val request = HttpRequest.newBuilder(URI.create("${GChatServer.baseUrl}/api/$action"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .apply { if (session != null) header("Authorization", "Bearer $session") }
                .build()
            GChatServer.httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete { response, throwable ->
                    if (throwable != null) {
                        GChatStatus.showNotice("Unable to reach global chat.")
                        return@whenComplete
                    }
                    val body = response.body() ?: ""
                    val token = runCatching {
                        JsonParser.parseString(body).asJsonObject.get("token").asString
                    }.getOrNull()
                    if (response.statusCode() !in 200..299 || token == null) {
                        GChatStatus.showNotice(
                            GChatProtocol.readError(body)
                                ?: "Request failed (${response.statusCode()})."
                        )
                    } else if (GChatSessionStore.save(username, GChatServer.baseUrl, token)) {
                        GChatStatus.showNotice(if (session == null) "Logged in as $username." else "Password changed.")
                    } else {
                        GChatStatus.showNotice("Could not save your login.")
                    }
                }
            true
        }.getOrElse {
            GChatStatus.showNotice("Unable to reach global chat.")
            false
        }
    }

}
