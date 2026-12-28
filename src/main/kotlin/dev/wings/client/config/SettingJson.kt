package dev.wings.client.config

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import dev.wings.client.Wing
import dev.wings.client.module.setting.BlockListSetting
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.ItemSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.NumberSetting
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
                    setting.name,
                    error
                )
            }
        }
    }

    fun writeAll(settings: List<Setting<*>>, target: JsonObject) {
        settings.forEach { setting ->
            target.add(setting.name, jsonValue(setting))
        }
    }

    private fun apply(setting: Setting<*>, settingsJson: JsonObject) {
        val element = settingsJson.get(setting.name) ?: return
        if (!element.isJsonPrimitive) {
            return
        }

        val primitive = element.asJsonPrimitive
        when (setting) {
            is KeybindSetting -> setting.set(primitive.asInt)
            is BooleanSetting -> setting.set(primitive.asBoolean)
            is ColorSetting -> setting.set(primitive.asInt)
            is NumberSetting -> setting.set(primitive.asDouble)
            is EnumSetting<*> -> setting.setByName(primitive.asString)
            is BlockListSetting -> setting.setByIds(primitive.asString)
            is ItemSetting -> setting.set(primitive.asString)
        }
    }

    private fun jsonValue(setting: Setting<*>): JsonElement {
        return when (setting) {
            is KeybindSetting -> JsonPrimitive(setting.value)
            is BooleanSetting -> JsonPrimitive(setting.value)
            is ColorSetting -> JsonPrimitive(setting.value)
            is NumberSetting -> JsonPrimitive(setting.value)
            is EnumSetting<*> -> JsonPrimitive(setting.value.name)
            is BlockListSetting -> JsonPrimitive(setting.ids())
            else -> JsonPrimitive(setting.value.toString())
        }
    }
}
