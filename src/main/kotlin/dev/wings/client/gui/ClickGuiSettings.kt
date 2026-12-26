package dev.wings.client.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.Setting

// ClickGUI settings

object ClickGuiSettings {
    val openKey = KeybindSetting(
        name = "Open GUI",
        defaultValue = InputConstants.KEY_BACKSLASH,
        description = "Keybind used to open the ClickGUI."
    )

    val tooltips = BooleanSetting(
        name = "Tooltips",
        defaultValue = true,
        description = "Show descriptions when hovering modules and settings."
    )

    val panelCollision = BooleanSetting(
        name = "Panel Collision",
        defaultValue = true,
        description = "Push category panels apart so they cannot overlap."
    )

    val generalSettings: List<Setting<*>> = listOf(openKey, tooltips, panelCollision)

    val all: List<Setting<*>> = generalSettings
}
