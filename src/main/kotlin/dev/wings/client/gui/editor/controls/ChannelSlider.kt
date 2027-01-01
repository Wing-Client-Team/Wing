package dev.wings.client.gui.editor.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.ControlRow
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.compose.WingMouse
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.ColorSetting
import kotlin.math.roundToInt

// Slider bound to one RGB channel of whichever color row is currently selected.
@Composable
internal fun ChannelSlider(channel: Int, target: ColorSetting) {
    val label = when (channel) {
        0 -> "Red"
        1 -> "Green"
        else -> "Blue"
    }
    val value = target.channel(channel)
    var dragging by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(value / 255f, tween(100))

    fun update(mouse: WingMouse) {
        val trackWidth = (mouse.width - 4).coerceAtLeast(1f)
        val fraction = ((mouse.x - 2) / trackWidth).coerceIn(0f, 1f)
        target.setChannel(channel, (fraction * 255f).roundToInt())
    }

    ControlRow(
        label = label,
        tooltip = TooltipInfo(
            "${target.name} - $label",
            "Drag to adjust the $label channel (currently $value)."
        ),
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
        value = value.toString(),
        keepHover = dragging
    ) {
        fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
        fill(1f, 0f, 1 + (drawWidth - 2) * progress, drawHeight, ClickGuiTheme.rowEnabled)
    }
}
