package dev.wings.client.gui.editor.screen

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.compose.WingScreen
import dev.wings.client.gui.editor.panel.UiEditorPanel
import dev.wings.client.gui.editor.panel.UiEditorState
import dev.wings.client.gui.editor.preview.UiEditorPreview

private const val WIDE_LAYOUT_WIDTH = 620
private const val EDITOR_WIDTH = 236
private const val MIN_PREVIEW_WIDTH = 220

// Coordinates the editor controls panel and the optional live preview.
class UiEditorScreen : WingScreen(UiEditorTab) {
    private val editorState = UiEditorState()
    private val preview = UiEditorPreview()

    @Composable
    override fun Content() {
        val top = contentTop
        val availableHeight = ((guiHeight - 6) - top).coerceAtLeast(60)
        val wide = guiWidth >= WIDE_LAYOUT_WIDTH
        val editorWidth = if (wide) EDITOR_WIDTH else minOf(300, maxOf(160, guiWidth - 16))
        val editorX = if (wide) 12 else (guiWidth - editorWidth) / 2

        UiEditorPanel(
            editorState,
            editorWidth,
            Modifier.offset(editorX.dp, top.dp).size(editorWidth.dp, availableHeight.dp)
        )

        val previewX = editorX + editorWidth + 10
        val previewWidth = guiWidth - previewX - 12
        if (wide && previewWidth >= MIN_PREVIEW_WIDTH) {
            preview.View(
                previewWidth,
                availableHeight,
                Modifier.offset(previewX.dp, top.dp).size(previewWidth.dp, availableHeight.dp)
            )
        }
    }
}
