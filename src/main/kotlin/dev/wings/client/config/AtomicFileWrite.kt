package dev.wings.client.config

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

// Writes a UTF-8 file through a temp file so a failed write cannot truncate the old one.
internal fun writeFileAtomically(target: Path, contents: String) {
    val parent = target.parent
    if (parent != null) {
        Files.createDirectories(parent)
    }
    val temp = target.resolveSibling("${target.fileName}.tmp")
    try {
        Files.writeString(temp, contents, StandardCharsets.UTF_8)
        val atomic = runCatching {
            Files.move(
                temp,
                target,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        }.isSuccess

        if (!atomic) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } catch (error: Exception) {
        try {
            Files.deleteIfExists(temp)
        } catch (_: Exception) {
            // Keep the original failure.
        }
        throw error
    }
}
