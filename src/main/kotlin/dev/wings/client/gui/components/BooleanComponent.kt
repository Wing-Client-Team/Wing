package dev.wings.client.gui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.BooleanSetting

@Composable
fun BooleanComponent(setting: BooleanSetting) {
    val progress by animateFloatAsState(if (setting.value) 1f else 0f, tween(70))

    ControlRow(
        label = setting.name,
        tooltip = setting.tooltip(),
        modifier = Modifier.wingMouse { press ->
            if (!press.secondary) setting.toggle()
            !press.secondary
        },
        labelColor = if (setting.value) ClickGuiTheme.textEnabled else ClickGuiTheme.text
    ) {
        if (progress > 0.01f) {
            fill(
                1f,
                0f,
                drawWidth - 1,
                drawHeight,
                ClickGuiTheme.withAlpha(ClickGuiTheme.rowEnabled, (0x5A * progress).toInt())
            )
        }
    }
}
