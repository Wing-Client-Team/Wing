package dev.wings.client.gui.editor.controls

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.editor.model.ThemePreset
import dev.wings.client.gui.editor.presets.UiEditorPresets
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

internal class PresetButton(
    val preset: ThemePreset
) : GuiComponent() {
    override val height: Int = 15

    fun tooltip(): TooltipInfo {
        return TooltipInfo(
            "Preset: ${preset.name}",
            "Apply the ${preset.name} palette, effects, and layout to the ClickGUI."
        )
    }

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val selected = UiEditorPresets.isSelected(preset)
        val hovered = isHovered(mouseX, mouseY)
        val border = if (selected) {
            ClickGuiTheme.opaque(preset.accent)
        } else {
            ClickGuiTheme.withAlpha(preset.accent, 0x66)
        }

        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, border)
        graphics.fill(
            x,
            y,
            x + width,
            y + height,
            ClickGuiTheme.withAlpha(preset.window, 0xE6)
        )
        if (hovered) {
            graphics.fill(
                x,
                y,
                x + width,
                y + height,
                ClickGuiTheme.withAlpha(ClickGuiTheme.tabHover, 0x1A)
            )
        }

        val dotSize = 6
        val dotX = x + 5
        val dotY = y + (height - dotSize) / 2
        graphics.fill(dotX, dotY, dotX + dotSize, dotY + dotSize, ClickGuiTheme.opaque(preset.accent))
        graphics.text(
            font,
            font.plainSubstrByWidth(preset.name, width - 16),
            dotX + dotSize + 4,
            y + (height - font.lineHeight + 1) / 2,
            if (selected) ClickGuiTheme.textHeader else ClickGuiTheme.text,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (action != ClickAction.LEFT || !isHovered(mouseX, mouseY)) {
            return false
        }

        UiEditorPresets.apply(preset)
        return true
    }
}
