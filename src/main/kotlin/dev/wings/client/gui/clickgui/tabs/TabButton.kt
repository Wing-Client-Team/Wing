package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.TooltipInfo
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class TabButton(
    val label: String,
    val description: String,
    private val action: () -> Unit
) {
    var x: Int = 0
        private set
    var y: Int = 0
        private set
    var width: Int = 0
        private set
    val height: Int = ClickGuiTheme.BUTTON_HEIGHT

    private var hoverProgress = 0.0f

    fun layout(x: Int, y: Int, width: Int) {
        this.x = x
        this.y = y
        this.width = width
    }

    fun contains(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= y && mouseY < y + height
    }

    fun render(graphics: GuiGraphicsExtractor, font: Font, mouseX: Int, mouseY: Int) {
        val hovered = contains(mouseX, mouseY)
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)

        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, ClickGuiTheme.buttonBorder)
        graphics.fill(x, y, x + width, y + height, ClickGuiTheme.buttonFill)
        if (hoverProgress > 0.01f) {
            graphics.fill(
                x + 1,
                y + 1,
                x + width - 1,
                y + height - 1,
                ClickGuiTheme.withAlpha(
                    ClickGuiTheme.buttonHover,
                    (0x1F * hoverProgress).toInt()
                )
            )
        }

        graphics.text(
            font,
            label,
            x + (width - font.width(label)) / 2,
            y + (height - font.lineHeight + 1) / 2,
            ClickGuiTheme.textHeader,
            true
        )
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, click: ClickAction): Boolean {
        if (click != ClickAction.LEFT || !contains(mouseX, mouseY)) {
            return false
        }

        action()
        return true
    }

    fun tooltip(): TooltipInfo? {
        if (description.isBlank()) {
            return null
        }
        return TooltipInfo(label, description)
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
