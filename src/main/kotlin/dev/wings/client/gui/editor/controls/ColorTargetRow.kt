package dev.wings.client.gui.editor.controls

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.editor.model.EditorColorTarget
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

internal class ColorTargetRow(
    private val target: EditorColorTarget,
    private val onSelect: () -> Unit
) : GuiComponent() {
    override val height: Int = 15

    var selected: Boolean = false

    fun tooltip(): TooltipInfo {
        return TooltipInfo(
            "${target.label} Color",
            "${target.description} Left-click to select it, then adjust the RGB channels below."
        )
    }

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY)
        val textY = y + (height - font.lineHeight + 1) / 2

        if (selected) {
            graphics.fill(
                x,
                y,
                x + width,
                y + height,
                ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0x2E)
            )
            graphics.fill(x, y, x + 2, y + height, ClickGuiTheme.accent)
        } else if (hovered) {
            graphics.fill(
                x,
                y,
                x + width,
                y + height,
                ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, 0x14)
            )
        }

        graphics.text(
            font,
            target.label,
            x + 7,
            textY,
            if (selected) ClickGuiTheme.textEnabled else ClickGuiTheme.text,
            true
        )

        val swatchRight = x + width - 5
        val swatchLeft = swatchRight - 14
        val swatchTop = y + 3
        val swatchBottom = y + height - 3
        graphics.fill(
            swatchLeft - 1,
            swatchTop - 1,
            swatchRight + 1,
            swatchBottom + 1,
            ClickGuiTheme.panelBorder
        )
        graphics.fill(
            swatchLeft,
            swatchTop,
            swatchRight,
            swatchBottom,
            ClickGuiTheme.opaque(target.setting.value)
        )

        val hex = target.setting.hex()
        graphics.text(
            font,
            hex,
            swatchLeft - 5 - font.width(hex),
            textY,
            ClickGuiTheme.textEnabled,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY) || action != ClickAction.LEFT) {
            return false
        }

        onSelect()
        return true
    }
}
