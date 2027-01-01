package dev.wings.client.gui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.WingMouse
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.NumberSetting

@Composable
fun SliderComponent(setting: NumberSetting) {
    var dragging by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(setting.fraction.toFloat(), tween(130))

    fun update(mouse: WingMouse) {
        val trackWidth = (mouse.width - 4).coerceAtLeast(1f)
        setting.setFromFraction(((mouse.x - 2) / trackWidth).toDouble())
    }

    ControlRow(
        label = setting.name,
        tooltip = setting.tooltip(),
        modifier = Modifier.wingMouse(
            onDrag = ::update,
            onRelease = { dragging = false }
        ) { press ->
            if (!press.secondary) {
                dragging = true
                update(press)
            }
            !press.secondary
        },
        value = setting.displayValue(),
        keepHover = dragging
    ) {
        fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
        fill(1f, 0f, 1 + (drawWidth - 2) * progress, drawHeight, ClickGuiTheme.rowEnabled)
    }
}
