package dev.wings.client.config

import com.google.gson.JsonObject
import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.module.ModuleRegistry
import dev.wings.client.module.setting.Setting

object ModuleConfig : JsonConfigFile("modules.json") {
    override val schemaVersion: Int = 1

    private val settingGroups = listOf(
        SettingGroup("Click GUI", ClickGuiSettings.all)
    )

    fun initialize() {
        initializeConfig {
            ModuleRegistry.all().forEach { module ->
                module.onChange { markDirty() }
                watch(module.settings)
            }
            settingGroups.forEach { group ->
                watch(group.settings)
            }
        }
    }

    override fun read(root: JsonObject) {
        ModuleRegistry.all().forEach { module ->
            val moduleJson = root.getAsJsonObject(module.configKey)
                ?: (if (module.configKey == module.name) null else root.getAsJsonObject(module.name))
                ?: return@forEach

            val settingsJson = moduleJson.getAsJsonObject("settings")
            if (settingsJson != null) {
                SettingJson.applyAll(module.settings, settingsJson, module.configKey)
            }

            // Apply settings first so onEnable() sees the loaded values.
            if (module.toggleable && module.persistEnabled) {
                val enabled = moduleJson.get("enabled")
                if (enabled != null && enabled.isJsonPrimitive) {
                    module.setEnabled(enabled.asBoolean)
                }
            }
        }

        settingGroups.forEach { group ->
            val groupJson = root.getAsJsonObject(group.key) ?: return@forEach
            val settingsJson = groupJson.getAsJsonObject("settings") ?: return@forEach
            SettingJson.applyAll(group.settings, settingsJson, group.key)
        }
    }

    override fun write(root: JsonObject) {
        ModuleRegistry.all().forEach { module ->
            val moduleJson = JsonObject()
            moduleJson.addProperty("enabled", if (module.persistEnabled) module.enabled else false)

            val settingsJson = JsonObject()
            SettingJson.writeAll(module.settings, settingsJson)
            moduleJson.add("settings", settingsJson)
            root.add(module.configKey, moduleJson)
        }
        settingGroups.forEach { group ->
            val groupJson = JsonObject()
            val settingsJson = JsonObject()
            SettingJson.writeAll(group.settings, settingsJson)
            groupJson.add("settings", settingsJson)
            root.add(group.key, groupJson)
        }
    }

    private data class SettingGroup(
        val key: String,
        val settings: List<Setting<*>>
    )
}
