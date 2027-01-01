package dev.wings.client.module.setting

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

abstract class Setting<T>(
    val name: String,
    defaultValue: T,
    val description: String = "",
    // Key in the config file, kept separate from the displayed name.
    val configKey: String = name
) {
    val defaultValue: T = defaultValue

    // Compose state, so open screens redraw when the value changes.
    var value: T by mutableStateOf(defaultValue)
        protected set

    // The ClickGUI hides the setting while this returns false.
    var visibleIf: () -> Boolean = { true }

    private val changeListeners = mutableListOf<() -> Unit>()

    fun onChange(listener: () -> Unit) {
        changeListeners += listener
    }

    open fun set(newValue: T) {
        value = newValue
        changeListeners.forEach { listener -> listener() }
    }

    fun reset() {
        set(defaultValue)
    }

    abstract fun encodeJson(): JsonElement

    abstract fun decodeJson(element: JsonElement)

    protected fun decodePrimitive(element: JsonElement, decode: (JsonPrimitive) -> Unit) {
        if (element.isJsonPrimitive) {
            decode(element.asJsonPrimitive)
        }
    }
}
