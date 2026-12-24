package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.EnumSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// Left click selects the next option and right
// click selects the previous option.
class EnumComponent(
    setting: EnumSetting<*>
) : SettingComponent<EnumSetting<*>>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    private var hoverProgress = 0.0f

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY)
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)

        graphics.fill(
            x + 1,
            y,
            x + width - 1,
            y + height,
            ClickGuiTheme.settingFill
        )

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

        when (action) {
            ClickAction.LEFT -> setting.next()
            ClickAction.RIGHT -> setting.previous()
            else -> return false
        }
        return true
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
