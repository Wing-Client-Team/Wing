package dev.wings.client.gui.components

import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.KeybindSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class KeybindComponent(
    setting: KeybindSetting
) : SettingComponent<KeybindSetting>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    private var listening = false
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
            if (listening) ClickGuiTheme.rowEnabled else ClickGuiTheme.settingFill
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

        val valueText = if (listening) "Press a key..." else setting.displayName()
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
            if (listening) ClickGuiTheme.textHeader else ClickGuiTheme.textEnabled,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) {
            return false
        }

        when (action) {
            ClickAction.LEFT -> beginListening()
            ClickAction.RIGHT -> {
                stopListening()
                setting.clear()
            }
            else -> return false
        }
        return true
    }

    private fun beginListening() {
        if (active !== this) {
            active?.stopListening()
        }
        active = this
        listening = true
    }

    private fun stopListening() {
        listening = false
        if (active === this) {
            active = null
        }
    }

    private fun finishListening(keyCode: Int) {
        if (keyCode != InputConstants.KEY_ESCAPE) {
            setting.set(keyCode)
        }
        listening = false
        active = null
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }

    companion object {
        private var active: KeybindComponent? = null

        fun isCapturing(): Boolean = active != null

        fun capture(keyCode: Int): Boolean {
            val component = active ?: return false
            component.finishListening(keyCode)
            return true
        }

        fun cancelActive() {
            active?.stopListening()
            active = null
        }
    }
}
