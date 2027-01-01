package dev.wings.client.gui.clickgui.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingFrame

// Shared framed window used by tabs and the UI Editor preview.
@Composable
internal fun WingWindow(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.wingFrame(ClickGuiTheme.windowBody, ClickGuiTheme.panelBorder)) {
        Box(
            Modifier.fillMaxWidth()
                .height((ClickGuiTheme.panelHeader + 1).dp)
                .drawBehind {
                    fill(
                        0f,
                        0f,
                        drawWidth,
                        drawHeight - 1,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 112)
                    )
                    fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.headerLine)
                }
                .padding(start = 3.dp, bottom = 1.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            WingText(title, ClickGuiTheme.textHeader)
        }
        Box(Modifier.fillMaxSize()) {
            content()
        }
    }
}
