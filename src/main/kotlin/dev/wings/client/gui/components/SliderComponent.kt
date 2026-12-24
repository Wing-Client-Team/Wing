package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.NumberSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class SliderComponent(
    setting: NumberSetting
) : SettingComponent<NumberSetting>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    private var dragging = false
    private var hoverProgress = 0.0f
    private var fillProgress = setting.fraction.toFloat()

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY) || dragging
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)
        fillProgress = approach(fillProgress, setting.fraction.toFloat(), 0.12f)

        graphics.fill(
            x + 1,
            y,
            x + width - 1,
            y + height,
            ClickGuiTheme.settingFill
        )

        val fillRight = x + 1 + ((width - 2) * fillProgress).toInt()
        if (fillRight > x + 1) {
            graphics.fill(
                x + 1,
                y,
                fillRight,
                y + height,
                ClickGuiTheme.rowEnabled
            )
        }

        if (hoverProgress > 0.01f) {
            graphics.fill(
                x + 1,
                y,
                x + width - 1,
                y + height,
                ClickGuiTheme.withAlpha(
                    ClickGuiTheme.settingHover,
                    (0x14 * hoverProgress).toInt()
                )
            )
        }

        graphics.fill(
            x,
            y + height - 1,
            x + width,
            y + height,
            ClickGuiTheme.settingLine
        )

        val valueText = setting.displayValue()
        val valueWidth = font.width(valueText)
        val textY = baseTextY(font)
        graphics.text(
            font,
            font.plainSubstrByWidth(setting.name, width - valueWidth - 12),
            x + 4,
            textY,
            ClickGuiTheme.text,
            true
        )
        graphics.text(
            font,
            valueText,
            x + width - 4 - valueWidth,
            textY,
            ClickGuiTheme.textEnabled,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) {
            return false
        }

        if (action != ClickAction.LEFT) {
            return false
        }

        dragging = true
        updateValue(mouseX)
        return true
    }

    override fun mouseDragged(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!dragging || action != ClickAction.LEFT) {
            return false
        }

        updateValue(mouseX)
        return true
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, action: ClickAction) {
        dragging = false
    }

    private fun updateValue(mouseX: Int) {
        val trackWidth = (width - 4).coerceAtLeast(1)
        setting.setFromFraction((mouseX - (x + 2)).toDouble() / trackWidth)
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
