package dev.wings.client.gui.components

import dev.wings.client.module.setting.Setting

abstract class SettingComponent<T : Setting<*>>(
    val setting: T
) : GuiComponent() {
    open fun tooltip(): TooltipInfo? {
        if (setting.description.isBlank()) {
            return null
        }
        return TooltipInfo(setting.name, setting.description)
    }
}
