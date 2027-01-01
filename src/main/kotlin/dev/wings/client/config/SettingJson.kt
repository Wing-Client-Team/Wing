package dev.wings.client.config

import com.google.gson.JsonObject
import dev.wings.client.Wing
import dev.wings.client.module.setting.Setting

// Shared JSON conversion for Setting values used by the config files.
internal object SettingJson {
    fun applyAll(settings: List<Setting<*>>, settingsJson: JsonObject, context: String) {
        settings.forEach { setting ->
            runCatching {
                apply(setting, settingsJson)
            }.onFailure { error ->
                Wing.logger.warn(
                    "Ignoring invalid Wing setting {}.{}",
                    context,
                    setting.configKey,
                    error
                )
            }
        }
    }

    fun writeAll(settings: List<Setting<*>>, target: JsonObject) {
        settings.forEach { setting ->
            target.add(setting.configKey, setting.encodeJson())
        }
    }

    private fun apply(setting: Setting<*>, settingsJson: JsonObject) {
        val element = settingsJson.get(setting.configKey)
            ?: (if (setting.configKey == setting.name) null else settingsJson.get(setting.name))
            ?: return
        setting.decodeJson(element)
    }
}
