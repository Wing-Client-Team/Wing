package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
    
// For enums that should be shown as something else than their name.
interface Labeled {
    val label: String
}

// A setting that cycles thru a fixed list of enums.
class EnumSetting<T : Enum<T>>(
    name: String,
    defaultValue: T,
    val values: List<T>,
    description: String = "",
    configKey: String = name
) : Setting<T>(name, defaultValue, description, configKey) {
    init {
        require(values.isNotEmpty()) { "values cannot be empty" }
        require(defaultValue in values) { "defaultValue must be one of values" }
    }

    fun next() {
        val index = values.indexOf(value)
        set(values[(index + 1) % values.size])
    }

    fun previous() {
        val index = values.indexOf(value)
        set(values[(index - 1 + values.size) % values.size])
    }

    fun setByName(name: String): Boolean {
        val match = values.firstOrNull { candidate ->
            candidate.name.equals(name, ignoreCase = true)
        } ?: values.firstOrNull { candidate ->
            display(candidate).equals(name, ignoreCase = true)
        } ?: return false

        set(match)
        return true
    }

    fun displayValue(): String = display(value)

    fun display(candidate: T): String {
        if (candidate is Labeled) return candidate.label
        return candidate.name
            .lowercase()
            .split('_')
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(value.name)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { setByName(it.asString) }
    }
}
