package dev.wings.client.gui.editor.screen

import dev.wings.client.gui.clickgui.tabs.ClickGuiTabScreen
import dev.wings.client.gui.editor.panel.UiEditorPanel
import dev.wings.client.gui.editor.preview.UiEditorPreview
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.components.clickAction
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent

// Coordinates the editor controls panel and the optional live preview.
class UiEditorScreen : ClickGuiTabScreen(UiEditorTab) {
    private val editorPanel = UiEditorPanel()
    private val preview = UiEditorPreview()

    override fun renderContent(graphics: GuiGraphicsExtractor) {
        val boundsTop = contentTop
        val availableHeight = ((height - 6) - boundsTop).coerceAtLeast(60)

        if (width >= WIDE_LAYOUT_WIDTH) {
            val editorWidth = EDITOR_WIDTH
            val editorX = 12
            editorPanel.render(
                graphics,
                font,
                mouseX,
                mouseY,
                editorX,
                boundsTop,
                editorWidth,
                availableHeight
            )

            val previewX = editorX + editorWidth + 10
            val previewWidth = width - previewX - 12
            if (previewWidth >= MIN_PREVIEW_WIDTH) {
                preview.render(graphics, font, previewX, boundsTop, previewWidth, availableHeight)
            }
        } else {
            val editorWidth = minOf(300, maxOf(160, width - 16))
            editorPanel.render(
                graphics,
                font,
                mouseX,
                mouseY,
                (width - editorWidth) / 2,
                boundsTop,
                editorWidth,
                availableHeight
            )
        }
    }

    override fun contentMouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        return editorPanel.mouseClicked(mouseX, mouseY, event.clickAction())
    }

    override fun contentMouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean {
        return editorPanel.mouseDragged(mouseX, mouseY, event.clickAction())
    }

    override fun contentMouseReleased(event: MouseButtonEvent): Boolean {
        editorPanel.mouseReleased(mouseX, mouseY, event.clickAction())
        return true
    }

    override fun contentMouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontal: Double,
        vertical: Double
    ): Boolean {
        return editorPanel.mouseScrolled(mouseX.toInt(), mouseY.toInt(), vertical)
    }

    override fun contentTooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        return editorPanel.tooltipAt(mouseX, mouseY)
    }

    companion object {
        private const val WIDE_LAYOUT_WIDTH = 620
        private const val EDITOR_WIDTH = 236
        private const val MIN_PREVIEW_WIDTH = 220
    }
}
