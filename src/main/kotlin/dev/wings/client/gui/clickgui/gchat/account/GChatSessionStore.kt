package dev.wings.client.gui.clickgui.gchat.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.wings.client.Wing
import dev.wings.client.config.writeFileAtomically
import net.fabricmc.loader.api.FabricLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

// Keeps the login session in wing/gchat-session.json. The password is never saved.
object GChatSessionStore {
    private val file: Path
        get() = FabricLoader.getInstance().gameDir.resolve("wing").resolve("gchat-session.json")

    // The token is only returned for the same name and server it was issued by.
    fun token(username: String, server: String): String? = runCatching {
        val root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).asJsonObject
        if (root.get("username").asString.equals(username, ignoreCase = true) &&
            root.get("server").asString == server
        ) {
            root.get("token").asString
        } else {
            null
        }
    }.getOrNull()

    fun save(username: String, server: String, token: String): Boolean = runCatching {
        val root = JsonObject().apply {
            addProperty("username", username)
            addProperty("server", server)
            addProperty("token", token)
        }
        writeFileAtomically(file, root.toString())
        true
    }.getOrElse {
        Wing.logger.warn("Failed to save the global chat session", it)
        false
    }

    fun clear() {
        runCatching { Files.deleteIfExists(file) }
            .onFailure { Wing.logger.warn("Failed to delete the global chat session", it) }
    }
}
