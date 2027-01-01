package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.platform.InputConstants

 // A single keyboard binding. Values are Minecraft input key codes, matching
 // net.minecraft.client.input.KeyEvent.key

class KeybindSetting(
    name: String,
    defaultValue: Int = InputConstants.UNKNOWN.value,
    description: String = "",
    configKey: String = name
) : Setting<Int>(name, defaultValue, description, configKey) {
    val isBound: Boolean
        get() = value != InputConstants.UNKNOWN.value

    fun displayName(): String {
        if (!isBound) {
            return "None"
        }

        return InputConstants.Type.KEYBOARD.getOrCreate(value).displayName.string
    }

    fun clear() {
        set(InputConstants.UNKNOWN.value)
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(value)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { set(it.asInt) }
    }
}
