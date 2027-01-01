package dev.wings.client.gui.clickgui.tabs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingFrame
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.gui.components.TooltipInfo

@Composable
internal fun TabButton(label: String, description: String, modifier: Modifier, onClick: () -> Unit) {
    val (source, hovered) = rememberHover(TooltipInfo(label, description))
    val hover by animateFloatAsState(if (hovered) 1f else 0f, tween(60))

    Box(
        modifier
            .height(ClickGuiTheme.BUTTON_HEIGHT.dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onClick()
                !press.secondary
            }
            .wingFrame(ClickGuiTheme.buttonFill, ClickGuiTheme.buttonBorder)
            .drawBehind {
                fill(
                    1f,
                    1f,
                    drawWidth - 1,
                    drawHeight - 1,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.buttonHover, (0x1F * hover).toInt())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        WingText(label, ClickGuiTheme.textHeader)
    }
}
