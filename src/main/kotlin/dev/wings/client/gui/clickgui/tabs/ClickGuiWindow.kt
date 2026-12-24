package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.HolidayDecor
import dev.wings.client.gui.editor.settings.UiEditorSettings
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// Shared framed window used by tabs and the UI Editor preview.
internal fun renderWindowFrame(
    graphics: GuiGraphicsExtractor,
    font: Font,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    title: String
) {
    graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, ClickGuiTheme.panelBorder)
    graphics.fill(x, y, x + width, y + height, ClickGuiTheme.windowBody)
    graphics.fill(
        x,
        y,
        x + width,
        y + ClickGuiTheme.panelHeader,
        ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 112)
    )
    if (UiEditorSettings.festiveDecorations.value && UiEditorSettings.showSeparators.value) {
        HolidayDecor.renderCandyLine(
            graphics,
            x,
            y + ClickGuiTheme.panelHeader,
            width,
            1
        )
    } else {
        graphics.fill(
            x,
            y + ClickGuiTheme.panelHeader,
            x + width,
            y + ClickGuiTheme.panelHeader + 1,
            ClickGuiTheme.headerLine
        )
    }
    HolidayDecor.renderSnowCap(graphics, x, y, width, title.hashCode())
    graphics.text(
        font,
        title,
        x + 3,
        y + (ClickGuiTheme.panelHeader - font.lineHeight + 1) / 2,
        ClickGuiTheme.textHeader,
        true
    )
}
