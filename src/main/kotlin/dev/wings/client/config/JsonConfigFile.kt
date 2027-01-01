package dev.wings.client.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.wings.client.Wing
import dev.wings.client.module.setting.Setting
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

// Handles a single wing/<fileName> JSON config with dirty-tracked atomic saves.
abstract class JsonConfigFile(private val fileName: String) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var file: Path? = null
    private var dirty = false
    private var initialized = false

    protected fun initializeConfig(registerListeners: () -> Unit) {
        if (initialized) {
            return
        }

        initialized = true
        file = FabricLoader.getInstance().gameDir
            .resolve("wing")
            .resolve(fileName)

        val result = load()

        registerListeners()
        ClientTickEvents.END_CLIENT_TICK.register {
            flush()
        }
        ClientLifecycleEvents.CLIENT_STOPPING.register {
            flush()
        }

        if (result != LoadResult.FAILED) {
            markDirty()
        }
    }

    protected fun watch(settings: Iterable<Setting<*>>) {
        settings.forEach { setting ->
            setting.onChange { markDirty() }
        }
    }

    fun configPath(): String? = file?.toString()

    fun saveNow(): Boolean {
        if (!initialized) {
            return false
        }

        return persist()
    }

    fun reload(): Boolean {
        if (!initialized) {
            return false
        }

        val loaded = load() == LoadResult.LOADED
        if (loaded) {
            dirty = false
        }
        return loaded
    }

    protected fun markDirty() {
        dirty = true
    }

    protected abstract fun read(root: JsonObject)

    protected abstract fun write(root: JsonObject)

    // Null leaves the config unversioned.
    protected open val schemaVersion: Int? = null

    // Called before read() when the file has an older schemaVersion.
    protected open fun migrate(root: JsonObject, fromVersion: Int) {}

    private fun flush() {
        if (!dirty) {
            return
        }

        persist()
    }

    // Only clears dirty after a successful save, so a failed save is retried.
    private fun persist(): Boolean {
        if (!save()) {
            return false
        }
        dirty = false
        return true
    }

    private enum class LoadResult {
        LOADED,
        MISSING,
        FAILED
    }

    private fun load(): LoadResult {
        val target = file ?: return LoadResult.FAILED
        if (!Files.exists(target)) {
            return LoadResult.MISSING
        }
        if (!Files.isRegularFile(target)) {
            Wing.logger.warn("Wing config path {} is not a regular file", target)
            return LoadResult.FAILED
        }

        val root = try {
            JsonParser.parseString(Files.readString(target, StandardCharsets.UTF_8))
                .asJsonObject
        } catch (error: Exception) {
            Wing.logger.warn("Failed to read Wing config from {}", target, error)
            backupCorruptFile(target)
            return LoadResult.FAILED
        }

        try {
            migrateSchema(root)
            read(root)
        } catch (error: Exception) {
            Wing.logger.warn("Failed to apply Wing config from {}", target, error)
            backupCorruptFile(target)
            return LoadResult.FAILED
        }

        Wing.logger.info("Loaded Wing config from {}", target)
        return LoadResult.LOADED
    }

    private fun migrateSchema(root: JsonObject) {
        val targetVersion = schemaVersion ?: return
        val version = root.get(SCHEMA_VERSION_KEY)?.let { element ->
            require(element.isJsonPrimitive) { "schemaVersion must be a number" }
            element.asInt
        } ?: 0

        if (version > targetVersion) {
            error("Config schema version $version is newer than supported version $targetVersion")
        }
        if (version < targetVersion) {
            migrate(root, version)
            root.addProperty(SCHEMA_VERSION_KEY, targetVersion)
        }
    }

    private fun backupCorruptFile(target: Path) {
        try {
            var backup = target.resolveSibling("${target.fileName}.bak")
            var suffix = 1
            while (Files.exists(backup)) {
                backup = target.resolveSibling("${target.fileName}.bak.$suffix")
                suffix++
            }
            Files.copy(target, backup)
            Wing.logger.warn("Backed up invalid Wing config to {}", backup)
        } catch (error: Exception) {
            Wing.logger.warn("Failed to back up invalid Wing config from {}", target, error)
        }
    }

    private fun save(): Boolean {
        val target = file ?: return false
        try {
            val root = JsonObject()
            schemaVersion?.let { version -> root.addProperty(SCHEMA_VERSION_KEY, version) }
            write(root)
            writeFileAtomically(target, gson.toJson(root))
        } catch (error: Exception) {
            Wing.logger.warn("Failed to save Wing config to {}", target, error)
            return false
        }
        return true
    }

    private companion object {
        const val SCHEMA_VERSION_KEY = "schemaVersion"
    }
}
