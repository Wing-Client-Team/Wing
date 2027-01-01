package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

// self-explanatory

class BooleanSetting(
    name: String,
    defaultValue: Boolean,
    description: String = "",
    configKey: String = name
) : Setting<Boolean>(name, defaultValue, description, configKey) {
    fun toggle() {
        set(!value)
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(value)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { set(it.asBoolean) }
    }
}
