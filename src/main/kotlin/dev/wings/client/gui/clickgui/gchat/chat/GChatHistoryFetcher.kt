package dev.wings.client.gui.clickgui.gchat.chat

import com.google.gson.JsonParser
import dev.wings.client.gui.clickgui.gchat.model.GChatMessage
import dev.wings.client.gui.clickgui.gchat.net.GChatProtocol
import dev.wings.client.gui.clickgui.gchat.net.GChatServer
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// Loads messages over HTTP.
class GChatHistoryFetcher(private val store: GChatMessageStore) {
    fun fetch(after: Long, onDone: (String?) -> Unit) {
        val request = try {
            HttpRequest.newBuilder(URI.create("${GChatServer.baseUrl}/api/messages?after=$after&limit=100"))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET()
                .build()
        } catch (exception: IllegalArgumentException) {
            onDone("Invalid global chat server URL.")
            return
        }

        try {
            GChatServer.httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete { response, throwable ->
                    var failure: String? = null
                    try {
                        if (throwable != null) {
                            failure = "Unable to reach global chat."
                            return@whenComplete
                        }

                        val body = response.body() ?: ""
                        if (response.statusCode() != 200) {
                            failure = GChatProtocol.readError(body)
                                ?: "Global chat server error (${response.statusCode()})."
                            return@whenComplete
                        }
                        if (body.length > GChatServer.MAX_RESPONSE_LENGTH) {
                            failure = "Global chat response is too large."
                            return@whenComplete
                        }

                        val root = JsonParser.parseString(body).asJsonObject
                        val array = root.getAsJsonArray("messages")
                        if (array == null) {
                            failure = "Invalid response from global chat."
                            return@whenComplete
                        }

                        val incoming = ArrayList<GChatMessage>()
                        for (element in array) {
                            if (incoming.size >= GChatMessageStore.MAX_CLIENT_MESSAGES) {
                                break
                            }
                            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                            GChatProtocol.parseMessage(obj)?.let { incoming += it }
                        }
                        store.sync(incoming)
                    } catch (exception: Exception) {
                        failure = "Invalid response from global chat."
                    } finally {
                        onDone(failure)
                    }
                }
        } catch (exception: Exception) {
            onDone("Unable to reach global chat.")
        }
    }

}
