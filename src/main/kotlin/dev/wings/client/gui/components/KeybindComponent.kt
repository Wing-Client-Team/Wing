package dev.wings.client.gui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.KeybindSetting

// The keybind currently waiting for a key press, if any.
object KeybindCapture {
    var active by mutableStateOf<KeybindSetting?>(null)
        private set

    fun begin(setting: KeybindSetting) {
        active = setting
    }

    fun capture(keyCode: Int) {
        val setting = active ?: return
        if (keyCode != InputConstants.KEY_ESCAPE) {
            setting.set(keyCode)
        }
        active = null
    }

    fun cancel() {
        active = null
    }
}

@Composable
fun KeybindComponent(setting: KeybindSetting) {
    val listening = KeybindCapture.active === setting

    ControlRow(
        label = setting.name,
        tooltip = setting.tooltip(),
        modifier = Modifier.wingMouse { press ->
            if (press.secondary) {
                if (KeybindCapture.active === setting) KeybindCapture.cancel()
                setting.clear()
            } else {
                KeybindCapture.begin(setting)
            }
            true
        },
        value = if (listening) "Press a key..." else setting.displayName(),
        valueColor = if (listening) ClickGuiTheme.textHeader else ClickGuiTheme.textEnabled
    ) {
        fill(
            1f,
            0f,
            drawWidth - 1,
            drawHeight,
            if (listening) ClickGuiTheme.rowEnabled else ClickGuiTheme.settingFill
        )
    }
}
