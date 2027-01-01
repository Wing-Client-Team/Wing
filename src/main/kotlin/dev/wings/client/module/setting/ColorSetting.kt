package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.Locale

// An opaque RGB color setting stored as 0xRRGGBB.
class ColorSetting(
    name: String,
    defaultValue: Int,
    description: String = "",
    configKey: String = name
) : Setting<Int>(name, normalize(defaultValue), description, configKey) {
    init {
        set(defaultValue)
    }

    override fun set(newValue: Int) {
        super.set(normalize(newValue))
    }

    val red: Int
        get() = (value shr 16) and 0xFF

    val green: Int
        get() = (value shr 8) and 0xFF

    val blue: Int
        get() = value and 0xFF

    fun setRed(channel: Int) {
        setRgb(channel, green, blue)
    }

    fun setGreen(channel: Int) {
        setRgb(red, channel, blue)
    }

    fun setBlue(channel: Int) {
        setRgb(red, green, channel)
    }

    fun setChannel(channel: Int, value: Int) {
        when (channel) {
            0 -> setRed(value)
            1 -> setGreen(value)
            2 -> setBlue(value)
        }
    }

    fun channel(channel: Int): Int {
        return when (channel) {
            0 -> red
            1 -> green
            else -> blue
        }
    }

    fun setRgb(red: Int, green: Int, blue: Int) {
        set(
            (red.coerceIn(0, 255) shl 16) or
                (green.coerceIn(0, 255) shl 8) or
                blue.coerceIn(0, 255)
        )
    }

    fun hex(): String = String.format(Locale.ROOT, "#%06X", value)

    override fun encodeJson(): JsonElement = JsonPrimitive(value)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { set(it.asInt) }
    }

    companion object {
        private fun normalize(color: Int): Int = color and 0xFFFFFF
    }
}
