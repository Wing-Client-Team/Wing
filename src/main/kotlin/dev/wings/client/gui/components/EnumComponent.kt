package dev.wings.client.gui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.EnumSetting

// Left click selects the next option and right
// click selects the previous option.
@Composable
fun EnumComponent(setting: EnumSetting<*>) {
    ControlRow(
        label = setting.name,
        tooltip = setting.tooltip(),
        modifier = Modifier.wingMouse { press ->
            if (press.secondary) setting.previous() else setting.next()
            true
        },
        value = setting.displayValue()
    ) {
        fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
    }
}
