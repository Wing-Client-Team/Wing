package dev.wings.client.gui.editor.controls

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.editor.settings.UiEditorSettings
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.module.setting.ColorSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.roundToInt

// Slider bound to one RGB channel of whichever color row is currently selected.
internal class ChannelSlider(
    private val channel: Int
) : GuiComponent() {
    var target: ColorSetting = UiEditorSettings.accentColor

    override val height: Int
        get() = ClickGuiTheme.settingHeight

    private var dragging = false
    private var hoverProgress = 0.0f
    private var fillProgress = 0.0f

    private val label = when (channel) {
        0 -> "Red"
        1 -> "Green"
        else -> "Blue"
    }

    fun tooltip(): TooltipInfo {
        val current = target.channel(channel)
        return TooltipInfo(
            "${target.name} - $label",
            "Drag to adjust the $label channel (currently $current)."
        )
    }

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHovered(mouseX, mouseY) || dragging
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)
        val value = target.channel(channel)
        fillProgress = approach(fillProgress, value / 255.0f, 0.15f)

        graphics.fill(x + 1, y, x + width - 1, y + height, ClickGuiTheme.settingFill)
        val fillRight = x + 1 + ((width - 2) * fillProgress).toInt()
        if (fillRight > x + 1) {
            graphics.fill(x + 1, y, fillRight, y + height, ClickGuiTheme.rowEnabled)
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
        graphics.fill(x, y + height - 1, x + width, y + height, ClickGuiTheme.settingLine)

        val valueText = value.toString()
        val textY = baseTextY(font)
        graphics.text(font, label, x + 4, textY, ClickGuiTheme.text, true)
        graphics.text(
            font,
            valueText,
            x + width - 4 - font.width(valueText),
            textY,
            ClickGuiTheme.textEnabled,
            true
        )
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY) || action != ClickAction.LEFT) {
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
        val fraction = ((mouseX - (x + 2)).toDouble() / trackWidth).coerceIn(0.0, 1.0)
        target.setChannel(channel, (fraction * 255.0).roundToInt())
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
