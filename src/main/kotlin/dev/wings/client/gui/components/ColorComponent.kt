package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.ColorSetting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Compact color row that expands into an HSV color wheel palette. The wheel
// selects hue and saturation, and the gradient bar underneath controls value.
class ColorComponent(
    setting: ColorSetting
) : SettingComponent<ColorSetting>(setting) {
    private var expanded = false
    private var draggingWheel = false
    private var draggingValue = false
    private var hoverProgress = 0.0f
    private var pointerInPicker = false

    private var hue = 0f
    private var saturation = 0f
    private var value = 0f
    private var lastRgb = -1

    init {
        syncFromSetting(force = true)
    }

    override val height: Int
        get() = headerHeight + if (expanded) pickerHeight() else 0

    private val headerHeight: Int
        get() = ClickGuiTheme.settingHeight

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        syncFromSetting()

        val headerHeight = ClickGuiTheme.settingHeight
        val headerHovered = isHeaderHovered(mouseX, mouseY)
        pointerInPicker = expanded && isHovered(mouseX, mouseY) && !headerHovered
        hoverProgress = approach(hoverProgress, if (headerHovered) 1.0f else 0.0f, 0.3f)

        graphics.fill(
            x + 1,
            y,
            x + width - 1,
            y + headerHeight,
            ClickGuiTheme.settingFill
        )
        if (expanded) {
            graphics.fill(
                x + 1,
                y,
                x + width - 1,
                y + headerHeight,
                ClickGuiTheme.withAlpha(ClickGuiTheme.rowEnabled, 0x28)
            )
        }
        if (hoverProgress > 0.01f) {
            graphics.fill(
                x + 1,
                y,
                x + width - 1,
                y + headerHeight,
                ClickGuiTheme.withAlpha(
                    ClickGuiTheme.settingHover,
                    (0x14 * hoverProgress).toInt()
                )
            )
        }
        val headerLineY = if (expanded) y + headerHeight - 1 else y + height - 1
        graphics.fill(
            x,
            headerLineY,
            x + width,
            headerLineY + 1,
            ClickGuiTheme.settingLine
        )

        val contentLeft = x + 4
        val swatchRight = x + width - 5
        val swatchLeft = swatchRight - 11
        val textY = y + (headerHeight - font.lineHeight + 1) / 2

        val valueText = setting.hex()
        val valueWidth = font.width(valueText)
        val availableWidth = (swatchLeft - 4 - contentLeft).coerceAtLeast(0)
        val labelWidth = font.width(setting.name)
        // Drop the hex readout on narrow panels so labels never overlap it.
        val showValue = labelWidth + 4 + valueWidth <= availableWidth
        val labelMaxWidth = if (showValue) {
            availableWidth - 4 - valueWidth
        } else {
            availableWidth
        }

        graphics.text(
            font,
            font.plainSubstrByWidth(setting.name, labelMaxWidth),
            contentLeft,
            textY,
            ClickGuiTheme.text,
            true
        )
        graphics.fill(
            swatchLeft,
            y + 2,
            swatchRight,
            y + headerHeight - 1,
            ClickGuiTheme.withAlpha(setting.value, 0xFF)
        )
        if (showValue) {
            graphics.text(
                font,
                valueText,
                swatchLeft - 4 - valueWidth,
                textY,
                ClickGuiTheme.textEnabled,
                true
            )
        }

        if (!expanded) {
            return
        }

        val pickerTop = y + headerHeight
        graphics.fill(
            x + 1,
            pickerTop,
            x + width - 1,
            y + height - 1,
            ClickGuiTheme.withAlpha(ClickGuiTheme.background, 0x66)
        )
        renderPicker(graphics, pickerTop)
        graphics.fill(
            x,
            y + height - 1,
            x + width,
            y + height,
            ClickGuiTheme.settingLine
        )
    }

    override fun tooltip(): TooltipInfo? {
        if (pointerInPicker || setting.description.isBlank()) {
            return null
        }

        return TooltipInfo(setting.name, setting.description)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        syncFromSetting()

        if (isHeaderHovered(mouseX, mouseY)) {
            if (action != ClickAction.LEFT) {
                return false
            }

            expanded = !expanded
            draggingWheel = false
            draggingValue = false
            return true
        }

        if (!expanded) {
            return false
        }
        if (action != ClickAction.LEFT) {
            return false
        }

        val wheel = wheelBounds()
        if (mouseX >= wheel.left - 2 && mouseX < wheel.right + 2 &&
            mouseY >= wheel.top - 2 && mouseY < wheel.bottom + 2
        ) {
            draggingWheel = true
            updateFromWheel(mouseX, mouseY)
            return true
        }

        val trackY = wheel.bottom + WHEEL_GAP
        if (mouseX >= wheel.left - 3 && mouseX < wheel.right + 3 &&
            mouseY >= trackY - 3 && mouseY < trackY + VALUE_TRACK_HEIGHT + 3
        ) {
            draggingValue = true
            updateFromValue(mouseX)
            return true
        }
        return false
    }

    override fun mouseDragged(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (action != ClickAction.LEFT) {
            return false
        }
        if (draggingWheel) {
            updateFromWheel(mouseX, mouseY)
            return true
        }
        if (draggingValue) {
            updateFromValue(mouseX)
            return true
        }
        return false
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, action: ClickAction) {
        draggingWheel = false
        draggingValue = false
    }

    private fun renderPicker(graphics: GuiGraphicsExtractor, pickerTop: Int) {
        val wheelSize = wheelSize()
        val wheelX = x + (width - wheelSize) / 2
        val wheelY = pickerTop + PICKER_TOP_PADDING

        val wheelHandle = ColorWheelTextures.wheel()
        graphics.blit(
            wheelHandle.textureView(),
            wheelHandle.sampler(),
            wheelX,
            wheelY,
            wheelX + wheelSize,
            wheelY + wheelSize,
            0f,
            1f,
            0f,
            1f
        )

        val radius = wheelSize / 2f
        val angle = hue * TAU
        val markerX = wheelX + radius + sin(angle) * saturation * radius
        val markerY = wheelY + radius - cos(angle) * saturation * radius
        val markerSize = minOf(13, wheelSize - 2).coerceAtLeast(7)
        val markerLeft = (markerX - markerSize / 2f).roundToInt()
        val markerTop = (markerY - markerSize / 2f).roundToInt()
        val markerHandle = ColorWheelTextures.marker()
        graphics.blit(
            markerHandle.textureView(),
            markerHandle.sampler(),
            markerLeft,
            markerTop,
            markerLeft + markerSize,
            markerTop + markerSize,
            0f,
            1f,
            0f,
            1f
        )

        val trackX = wheelX
        val trackY = wheelY + wheelSize + WHEEL_GAP
        val trackWidth = wheelSize
        graphics.fill(
            trackX - 1,
            trackY - 1,
            trackX + trackWidth + 1,
            trackY + VALUE_TRACK_HEIGHT + 1,
            0x80000000.toInt()
        )
        val segments = trackWidth.coerceAtMost(64).coerceAtLeast(2)
        for (index in 0 until segments) {
            val start = index * trackWidth / segments
            val end = (index + 1) * trackWidth / segments
            if (end <= start) {
                continue
            }
            val fraction = index.toFloat() / (segments - 1)
            val color = ColorMath.hsvToRgb(hue, saturation, fraction)
            graphics.fill(
                trackX + start,
                trackY,
                trackX + end,
                trackY + VALUE_TRACK_HEIGHT,
                0xFF000000.toInt() or color
            )
        }

        val thumbOffset = (value * (trackWidth - 1)).roundToInt()
            .coerceIn(0, trackWidth - 1)
        val thumbX = trackX + thumbOffset
        graphics.fill(
            thumbX - 1,
            trackY - 2,
            thumbX + 2,
            trackY + VALUE_TRACK_HEIGHT + 2,
            0xE0000000.toInt()
        )
        graphics.fill(
            thumbX,
            trackY - 1,
            thumbX + 1,
            trackY + VALUE_TRACK_HEIGHT + 1,
            0xFFFFFFFF.toInt()
        )
    }

    private fun updateFromWheel(mouseX: Int, mouseY: Int) {
        val wheel = wheelBounds()
        val radius = (wheel.right - wheel.left) / 2f
        val dx = (mouseX - (wheel.left + wheel.right) / 2f) / radius
        val dy = (mouseY - (wheel.top + wheel.bottom) / 2f) / radius
        val distance = sqrt(dx * dx + dy * dy)
        if (distance > 0.0001f) {
            val angle = atan2(dx, -dy)
            hue = ((angle / TAU) + 1f) % 1f
        }
        saturation = distance.coerceIn(0f, 1f)
        applyHsv()
    }

    private fun updateFromValue(mouseX: Int) {
        val wheel = wheelBounds()
        val trackWidth = (wheel.right - wheel.left).coerceAtLeast(1)
        val fraction = (mouseX - wheel.left).toFloat() / (trackWidth - 1).coerceAtLeast(1)
        value = fraction.coerceIn(0f, 1f)
        applyHsv()
    }

    private fun applyHsv() {
        val rgb = ColorMath.hsvToRgb(hue, saturation, value)
        lastRgb = rgb
        setting.set(rgb)
    }

    private fun syncFromSetting(force: Boolean = false) {
        if (!force && setting.value == lastRgb) {
            return
        }
        val hsv = ColorMath.rgbToHsv(setting.value)
        hue = hsv.hue
        saturation = hsv.saturation
        value = hsv.value
        lastRgb = setting.value
    }

    private fun wheelSize(): Int {
        return minOf(72, (width - 16).coerceAtLeast(20))
    }

    private fun pickerHeight(): Int {
        return PICKER_TOP_PADDING + wheelSize() + WHEEL_GAP +
            VALUE_TRACK_HEIGHT + PICKER_BOTTOM_PADDING
    }

    private data class Bounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private fun wheelBounds(): Bounds {
        val wheelSize = wheelSize()
        val left = x + (width - wheelSize) / 2
        val top = y + headerHeight + PICKER_TOP_PADDING
        return Bounds(left, top, left + wheelSize, top + wheelSize)
    }

    private fun isHeaderHovered(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= y && mouseY < y + headerHeight
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }

    private companion object {
        const val TAU = 6.2831855f
        const val PICKER_TOP_PADDING = 7
        const val WHEEL_GAP = 7
        const val VALUE_TRACK_HEIGHT = 7
        const val PICKER_BOTTOM_PADDING = 6
    }
}
