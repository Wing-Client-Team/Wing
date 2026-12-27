package dev.wings.client.gui.clickgui.gchat.net

import dev.wings.client.gui.clickgui.gchat.model.GChatMessage
import com.google.gson.JsonObject
import com.google.gson.JsonParser

object GChatProtocol {
    private const val MAX_USERNAME_LENGTH = 16
    private const val MAX_MESSAGE_LENGTH = 256
    private const val MAX_ERROR_LENGTH = 200
    const val MAX_REALTIME_FRAME_LENGTH = 8 * 1024

    private val forbiddenCharacters = Regex(
        "[\\u0000-\\u001F\\u007F-\\u009F\\u00A7\\u00AD\\u061C\\u115F\\u1160\\u200B-\\u200F\\u2028-\\u202E\\u2060-\\u206F\\u3164\\uFEFF\\uFFA0]"
    )

    fun sanitizeUsername(value: String): String? {
        val cleaned = forbiddenCharacters.replace(value, "").trim()
        if (cleaned.isEmpty() || cleaned.length > MAX_USERNAME_LENGTH) {
            return null
        }
        return cleaned
    }

    fun sanitizeMessage(value: String): String? {
        val cleaned = forbiddenCharacters.replace(value, "").trim()
        if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length) > MAX_MESSAGE_LENGTH) {
            return null
        }
        return cleaned
    }

    fun parseMessage(obj: JsonObject): GChatMessage? {
        val idElement = obj.get("id") ?: return null
        if (!idElement.isJsonPrimitive) {
            return null
        }
        val idPrimitive = idElement.asJsonPrimitive
        if (!idPrimitive.isNumber) {
            return null
        }
        val id = runCatching { idPrimitive.asLong }.getOrNull() ?: return null
        if (id <= 0L) {
            return null
        }

        val username = readString(obj, "username") ?: return null
        val message = readString(obj, "message") ?: return null
        val cleanUsername = sanitizeUsername(username) ?: return null
        val cleanMessage = sanitizeMessage(message) ?: return null
        return GChatMessage(id, cleanUsername, cleanMessage)
    }

    fun parseRealtimeMessage(frame: String): GChatMessage? {
        if (frame.isEmpty() || frame.length > MAX_REALTIME_FRAME_LENGTH) {
            return null
        }
        return runCatching {
            val rootElement = JsonParser.parseString(frame)
            if (!rootElement.isJsonObject) {
                return@runCatching null
            }
            val root = rootElement.asJsonObject
            val type = readString(root, "type")
            if (type != "message") {
                return@runCatching null
            }
            val messageElement = root.get("message")
            if (messageElement == null || !messageElement.isJsonObject) {
                return@runCatching null
            }
            parseMessage(messageElement.asJsonObject)
        }.getOrNull()
    }

    fun readError(body: String): String? {
        if (body.isEmpty() || body.length > 4096) {
            return null
        }
        return runCatching {
            val element = JsonParser.parseString(body).asJsonObject.get("error")
                ?: return@runCatching null
            if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) {
                return@runCatching null
            }
            val error = forbiddenCharacters.replace(element.asString, "").trim()
            if (error.isEmpty() || error.length > MAX_ERROR_LENGTH) null else error
        }.getOrNull()
    }

    private fun readString(obj: JsonObject, key: String): String? {
        val element = obj.get(key) ?: return null
        if (!element.isJsonPrimitive) {
            return null
        }
        val primitive = element.asJsonPrimitive
        if (!primitive.isString) {
            return null
        }
        return primitive.asString
    }
}
