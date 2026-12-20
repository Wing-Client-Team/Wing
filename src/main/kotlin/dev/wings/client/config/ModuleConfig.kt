package dev.wings.client.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import dev.wings.client.Wing
import dev.wings.client.module.ModuleRegistery
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

object ModuleConfig {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    private var file: Path? = null
    private var dirty = false
    private var initialized = false

    fun initialize() {
        if (initialized) {
            return
        }

        initialized = true
        file = FabricLoader.getInstance().gameDir
            .resolve("wing")
            .resolve("modules.json")

        load()

        ModuleRegistery.all().forEach { module ->
            module.onChange { markDirty() }
            module.settings.forEach { setting ->
                setting.onChange { markDirty() }
            }
        }

        ClientTickEvents.END_CLIENT_TICK.register {
            flush()
        }
        ClientLifecycleEvents.CLIENT_STOPPING.register {
            flush()
        }

        markDirty()
    }

    fun configPath(): String? = file?.toString()

    fun saveNow(): Boolean {
        if (!initialized) {
            return false
        }

        dirty = false
        return save()
    }

    fun reload(): Boolean {
        if (!initialized) {
            return false
        }

        val loaded = load()
        if (loaded) {
            dirty = false
        }
        return loaded
    }

    private fun markDirty() {
        dirty = true
    }

    private fun flush() {
        if (!dirty) {
            return
        }

        dirty = false
        save()
    }

    private fun load(): Boolean {
        val target = file ?: return false
        if (!Files.isRegularFile(target)) {
            return false
        }

        val root = try {
            JsonParser.parseString(Files.readString(target, StandardCharsets.UTF_8))
                .asJsonObject
        } catch (error: Exception) {
            Wing.logger.warn("Failed to read Wing config from {}", target, error)
            return false
        }

        Wing.logger.info("Loaded Wing modules from {}", target)

        ModuleRegistery.all().forEach { module ->
            val moduleJson = root.getAsJsonObject(module.name) ?: return@forEach
            if (module.toggleable) {
                val enabled = moduleJson.get("enabled")
                if (enabled != null && enabled.isJsonPrimitive) {
                    module.setEnabled(enabled.asBoolean)
                }
            }

            val settingsJson = moduleJson.getAsJsonObject("settings") ?: return@forEach
            module.settings.forEach { setting ->
                runCatching {
                    applySetting(setting, settingsJson)
                }.onFailure { error ->
                    Wing.logger.warn(
                        "Ignoring invalid Wing setting {}.{}",
                        module.name,
                        setting.name,
                        error
                    )
                }
            }
        }

        return true
    }

    private fun applySetting(setting: Setting<*>, settingsJson: JsonObject) {
        val element = settingsJson.get(setting.name) ?: return
        if (!element.isJsonPrimitive) {
            return
        }

        val primitive = element.asJsonPrimitive
        when (setting) {
            is KeybindSetting -> setting.set(primitive.asInt)
            is BooleanSetting -> setting.set(primitive.asBoolean)
            is NumberSetting -> setting.set(primitive.asDouble)
            is EnumSetting<*> -> setting.setByName(primitive.asString)
        }
    }

    private fun save(): Boolean {
        val target = file ?: return false
        try {
            Files.createDirectories(target.parent)
            val temp = target.resolveSibling("${target.fileName}.tmp")
            Files.writeString(temp, gson.toJson(buildJson()), StandardCharsets.UTF_8)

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
            Wing.logger.warn("Failed to save Wing config to {}", target, error)
            return false
        }
        return true
    }

    private fun buildJson(): JsonObject {
        val root = JsonObject()
        ModuleRegistery.all().forEach { module ->
            val moduleJson = JsonObject()
            moduleJson.addProperty("enabled", module.enabled)

            val settingsJson = JsonObject()
            module.settings.forEach { setting ->
                settingsJson.add(setting.name, settingJsonValue(setting))
            }
            moduleJson.add("settings", settingsJson)
            root.add(module.name, moduleJson)
        }
        return root
    }

    private fun settingJsonValue(setting: Setting<*>): JsonElement {
        return when (setting) {
            is KeybindSetting -> JsonPrimitive(setting.value)
            is BooleanSetting -> JsonPrimitive(setting.value)
            is NumberSetting -> JsonPrimitive(setting.value)
            is EnumSetting<*> -> JsonPrimitive(setting.value.name)
            else -> JsonPrimitive(setting.value.toString())
        }
    }
}
