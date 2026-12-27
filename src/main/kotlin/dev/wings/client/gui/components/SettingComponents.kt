package dev.wings.client.gui.components

import dev.wings.client.module.setting.BlockListSetting
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.ItemSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting

// Maps module settings to their controls.
object SettingComponents {
    fun create(setting: Setting<*>): GuiComponent? {
        return when (setting) {
            is BooleanSetting -> BooleanComponent(setting)
            is ColorSetting -> ColorComponent(setting)
            is NumberSetting -> SliderComponent(setting)
            is EnumSetting<*> -> EnumComponent(setting)
            is KeybindSetting -> KeybindComponent(setting)
            is BlockListSetting -> BlockListComponent(setting)
            is ItemSetting -> ItemComponent(setting)
            else -> null
        }
    }
}
