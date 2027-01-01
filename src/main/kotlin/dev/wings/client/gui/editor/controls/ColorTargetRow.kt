package dev.wings.client.gui.editor.controls

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import dev.wings.client.gui.editor.model.EditorColorTarget

@Composable
internal fun ColorTargetRow(target: EditorColorTarget, selected: Boolean, onSelect: () -> Unit) {
    val (source, hovered) = rememberHover(
        TooltipInfo(
            "${target.label} Color",
            "${target.description} Left-click to select it, then adjust the RGB channels below."
        )
    )

    Row(
        Modifier.fillMaxWidth()
            .height(15.dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onSelect()
                !press.secondary
            }
            .drawBehind {
                if (selected) {
                    fill(
                        0f,
                        0f,
                        drawWidth,
                        drawHeight,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0x2E)
                    )
                    fill(0f, 0f, 2f, drawHeight, ClickGuiTheme.accent)
                } else if (hovered) {
                    fill(
                        0f,
                        0f,
                        drawWidth,
                        drawHeight,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, 0x14)
                    )
                }
            }
            .padding(start = 7.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WingText(
            target.label,
            if (selected) ClickGuiTheme.textEnabled else ClickGuiTheme.text,
            Modifier.weight(1f)
        )
        WingText(target.setting.hex(), ClickGuiTheme.textEnabled)
        Spacer(Modifier.width(5.dp))
        Box(
            Modifier.size(14.dp, 9.dp)
                .wingFrame(ClickGuiTheme.opaque(target.setting.value), ClickGuiTheme.panelBorder)
        )
    }
}
