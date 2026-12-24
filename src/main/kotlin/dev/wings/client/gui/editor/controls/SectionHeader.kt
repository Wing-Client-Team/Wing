package dev.wings.client.gui.editor.controls

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.TooltipInfo
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// Collapsible section heading with an optional reset action on the right.
internal class SectionHeader(
    private val titleProvider: () -> String,
    private val onReset: (() -> Unit)? = null
) : GuiComponent() {
    override val height: Int = 11

    var collapsed: Boolean = false

    private var resetLeft = 0
    private var resetRight = 0
    private var resetTop = 0
    private var resetBottom = 0

    fun tooltip(mouseX: Int, mouseY: Int): TooltipInfo? {
        if (onReset == null || !isOverReset(mouseX, mouseY)) {
            return null
        }
        return TooltipInfo(
            "Reset ${titleProvider()}",
            "Restore the default values for this section."
        )
    }

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY)
        if (hovered) {
            graphics.fill(
                x - 1,
                y - 1,
                x + width,
                y + height,
                ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0x14)
            )
        }

        graphics.fill(x - 1, y, x + 1, y + font.lineHeight, ClickGuiTheme.accent)

        val indicator = if (collapsed) "+" else "-"
        val indicatorX = x + width - 4 - font.width(indicator)
        val resetText = "Reset"
        val resetWidth = font.width(resetText)
        val resetX = indicatorX - 6 - resetWidth
        val titleRight = if (onReset != null) resetX - 5 else indicatorX - 5
        val title = font.plainSubstrByWidth(titleProvider(), (titleRight - (x + 4)).coerceAtLeast(8))

        graphics.text(
            font,
            title,
            x + 4,
            y,
            if (hovered) ClickGuiTheme.text else ClickGuiTheme.textMuted,
            true
        )
        graphics.text(font, indicator, indicatorX, y, ClickGuiTheme.textMuted, true)

        if (onReset != null) {
            resetLeft = resetX
            resetRight = resetX + resetWidth
            resetTop = y
            resetBottom = y + height
            graphics.text(
                font,
                resetText,
                resetX,
                y,
                if (isOverReset(mouseX, mouseY)) ClickGuiTheme.accent else ClickGuiTheme.textMuted,
                true
            )
        } else {
            resetLeft = 0
            resetRight = 0
            resetTop = 0
            resetBottom = 0
        }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) {
            return false
        }

        when (action) {
            ClickAction.LEFT -> {
                if (isOverReset(mouseX, mouseY)) {
                    onReset?.invoke()
                    return true
                }
                collapsed = !collapsed
                return true
            }

            else -> return false
        }
    }

    private fun isOverReset(mouseX: Int, mouseY: Int): Boolean {
        return onReset != null &&
            resetRight > resetLeft &&
            mouseX >= resetLeft && mouseX < resetRight &&
            mouseY >= resetTop && mouseY < resetBottom
    }
}
