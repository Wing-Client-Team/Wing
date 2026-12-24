package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.BooleanSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class BooleanComponent(
    setting: BooleanSetting
) : SettingComponent<BooleanSetting>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    private var enabledProgress = if (setting.value) 1.0f else 0.0f
    private var hoverProgress = 0.0f

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY)
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)
        enabledProgress = approach(
            enabledProgress,
            if (setting.value) 1.0f else 0.0f,
            0.25f
        )

        if (enabledProgress > 0.01f) {
            graphics.fill(
                x + 1,
                y,
                x + width - 1,
                y + height,
                ClickGuiTheme.withAlpha(
                    ClickGuiTheme.rowEnabled,
                    (0x5A * enabledProgress).toInt()
                )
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

        val textColor = if (setting.value) {
            ClickGuiTheme.textEnabled
        } else {
            ClickGuiTheme.text
        }
        val textY = baseTextY(font)
        graphics.text(
            font,
            font.plainSubstrByWidth(setting.name, width - 8),
            x + 4,
            textY,
            textColor,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) {
            return false
        }

        when (action) {
            ClickAction.LEFT -> setting.toggle()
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
