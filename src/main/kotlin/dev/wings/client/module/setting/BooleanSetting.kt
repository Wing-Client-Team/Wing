package dev.wings.client.module.setting

// self-explanatory

class BooleanSetting(
    name: String,
    defaultValue: Boolean,
    description: String = ""
) : Setting<Boolean>(name, defaultValue, description) {
    fun toggle() {
        set(!value)
    }
}
