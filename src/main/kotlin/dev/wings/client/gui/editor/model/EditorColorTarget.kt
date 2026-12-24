package dev.wings.client.gui.editor.model

import dev.wings.client.module.setting.ColorSetting

internal data class EditorColorTarget(
    val label: String,
    val setting: ColorSetting,
    val description: String
)
