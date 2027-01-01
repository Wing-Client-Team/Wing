package dev.wings.client.gui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.module.setting.BlockListSetting
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.ItemSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting

// Maps module settings to their controls.
@Composable
fun SettingRow(setting: Setting<*>, openPalettes: MutableSet<ColorSetting>) {
    when (setting) {
        is BooleanSetting -> BooleanComponent(setting)
        is ColorSetting -> ColorComponent(setting, openPalettes)
        is NumberSetting -> SliderComponent(setting)
        is EnumSetting<*> -> EnumComponent(setting)
        is KeybindSetting -> KeybindComponent(setting)
        is BlockListSetting -> BlockListComponent(setting)
        is ItemSetting -> ItemComponent(setting)
        else -> Unit
    }
}

// Must match what SettingRow draws: panels are arranged before they are measured.
fun settingRowHeight(setting: Setting<*>, width: Int, openPalettes: Set<ColorSetting>): Int {
    val palette = if (setting is ColorSetting && setting in openPalettes) pickerHeight(width) else 0
    return ClickGuiTheme.settingHeight + palette
}

// The row every simple control shares: its own fill, a hover tint, a divider,
// the name on the left and an optional value on the right.
@Composable
internal fun ControlRow(
    label: String,
    tooltip: TooltipInfo?,
    modifier: Modifier,
    labelColor: Int = ClickGuiTheme.text,
    value: String = "",
    valueColor: Int = ClickGuiTheme.textEnabled,
    keepHover: Boolean = false,
    background: DrawScope.() -> Unit
) {
    val (source, hovered) = rememberHover(tooltip)
    val hover by animateFloatAsState(if (hovered || keepHover) 1f else 0f, tween(60))

    Row(
        modifier
            .fillMaxWidth()
            .height(ClickGuiTheme.settingHeight.dp)
            .hoverable(source)
            .drawBehind {
                background()
                fill(
                    1f,
                    0f,
                    drawWidth - 1,
                    drawHeight,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, (0x14 * hover).toInt())
                )
                fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.settingLine)
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WingText(label, labelColor, Modifier.weight(1f))
        if (value.isNotEmpty()) {
            WingText(value, valueColor, Modifier.padding(start = 4.dp))
        }
    }
}
