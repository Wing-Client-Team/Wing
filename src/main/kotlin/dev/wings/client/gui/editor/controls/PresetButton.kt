package dev.wings.client.gui.editor.controls

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingFrame
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.gui.editor.model.ThemePreset
import dev.wings.client.gui.editor.presets.UiEditorPresets

@Composable
internal fun PresetButton(preset: ThemePreset, modifier: Modifier) {
    val (source, hovered) = rememberHover(
        TooltipInfo(
            "Preset: ${preset.name}",
            "Apply the ${preset.name} palette, effects, and layout to the ClickGUI."
        )
    )
    val selected = UiEditorPresets.isSelected(preset)
    val border = if (selected) {
        ClickGuiTheme.opaque(preset.accent)
    } else {
        ClickGuiTheme.withAlpha(preset.accent, 0x66)
    }

    Row(
        modifier
            .height(15.dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) UiEditorPresets.apply(preset)
                !press.secondary
            }
            .wingFrame(ClickGuiTheme.withAlpha(preset.window, 0xE6), border)
            .drawBehind {
                if (hovered) {
                    fill(
                        0f,
                        0f,
                        drawWidth,
                        drawHeight,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.tabHover, 0x1A)
                    )
                }
                val dotTop = (drawHeight - 6) / 2
                fill(5f, dotTop, 11f, dotTop + 6, ClickGuiTheme.opaque(preset.accent))
            }
            .padding(start = 15.dp, end = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WingText(preset.name, if (selected) ClickGuiTheme.textHeader else ClickGuiTheme.text)
    }
}
