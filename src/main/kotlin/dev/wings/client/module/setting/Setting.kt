package dev.wings.client.module.setting

abstract class Setting<T>(
    val name: String,
    defaultValue: T,
    val description: String = ""
) {
    val defaultValue: T = defaultValue

    var value: T = defaultValue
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
}
