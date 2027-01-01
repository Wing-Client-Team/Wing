package dev.wings.client.gui.editor.controls

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import dev.wings.client.gui.compose.wingMouse

// Collapsible section heading with an optional reset action on the right.
@Composable
internal fun SectionHeader(
    title: String,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onReset: (() -> Unit)? = null
) {
    val (source, hovered) = rememberHover()

    Row(
        Modifier.fillMaxWidth()
            .height(11.dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onToggle()
                !press.secondary
            }
            .drawBehind {
                if (hovered) {
                    fill(
                        -1f,
                        -1f,
                        drawWidth,
                        drawHeight,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0x14)
                    )
                }
                fill(-1f, 0f, 1f, 9f, ClickGuiTheme.accent)
            }
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WingText(
            title,
            if (hovered) ClickGuiTheme.text else ClickGuiTheme.textMuted,
            Modifier.weight(1f)
        )
        if (onReset != null) {
            ResetLink(title, onReset)
            Spacer(Modifier.width(6.dp))
        }
        WingText(if (collapsed) "+" else "-", ClickGuiTheme.textMuted)
    }
}

@Composable
private fun ResetLink(title: String, onReset: () -> Unit) {
    val (source, hovered) = rememberHover(
        TooltipInfo("Reset $title", "Restore the default values for this section.")
    )

    Box(
        Modifier.hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onReset()
                !press.secondary
            }
    ) {
        WingText("Reset", if (hovered) ClickGuiTheme.accent else ClickGuiTheme.textMuted)
    }
}
