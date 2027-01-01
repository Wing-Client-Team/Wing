package dev.wings.client.gui.components

import dev.wings.client.module.setting.Setting

data class TooltipInfo(
    val title: String,
    val description: String
)

internal fun Setting<*>.tooltip(): TooltipInfo? {
    return if (description.isBlank()) null else TooltipInfo(name, description)
}
