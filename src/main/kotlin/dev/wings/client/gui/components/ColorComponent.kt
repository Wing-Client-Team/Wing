package dev.wings.client.gui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.WingMouse
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.gui.compose.wingText
import dev.wings.client.module.setting.ColorSetting
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = 6.2831855f
private const val PICKER_TOP_PADDING = 7
private const val WHEEL_GAP = 7
private const val VALUE_TRACK_HEIGHT = 7
private const val PICKER_BOTTOM_PADDING = 6

private enum class PickerDrag { NONE, WHEEL, VALUE }

private fun wheelSize(width: Int): Int = minOf(72, (width - 16).coerceAtLeast(20))

internal fun pickerHeight(width: Int): Int {
    return PICKER_TOP_PADDING + wheelSize(width) + WHEEL_GAP +
        VALUE_TRACK_HEIGHT + PICKER_BOTTOM_PADDING
}

// Compact color row that expands into an HSV color wheel palette. The wheel
// selects hue and saturation, and the gradient bar underneath controls value.
@Composable
fun ColorComponent(setting: ColorSetting, openPalettes: MutableSet<ColorSetting>) {
    val expanded = setting in openPalettes

    Column(Modifier.fillMaxWidth()) {
        ColorHeader(setting, expanded) {
            if (!openPalettes.remove(setting)) openPalettes.add(setting)
        }
        if (expanded) {
            ColorPicker(setting)
        }
    }
}

@Composable
private fun ColorHeader(setting: ColorSetting, expanded: Boolean, onToggle: () -> Unit) {
    val (source, hovered) = rememberHover(setting.tooltip())
    val hover by animateFloatAsState(if (hovered) 1f else 0f, tween(60))
    val measurer = rememberTextMeasurer()
    val style = wingText(ClickGuiTheme.text)
    val density = LocalDensity.current.density

    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .height(ClickGuiTheme.settingHeight.dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onToggle()
                !press.secondary
            }
            .drawBehind {
                fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
                if (expanded) {
                    fill(
                        1f,
                        0f,
                        drawWidth - 1,
                        drawHeight,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.rowEnabled, 0x28)
                    )
                }
                fill(
                    1f,
                    0f,
                    drawWidth - 1,
                    drawHeight,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, (0x14 * hover).toInt())
                )
                fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.settingLine)
                fill(
                    drawWidth - 16,
                    2f,
                    drawWidth - 5,
                    drawHeight - 1,
                    ClickGuiTheme.opaque(setting.value)
                )
            }
    ) {
        val hex = setting.hex()
        // Drop the hex readout on narrow panels so labels never overlap it.
        val textWidth = measurer.measure(setting.name, style).size.width +
            measurer.measure(hex, style).size.width
        val showValue = textWidth / density + 28 <= maxWidth.value

        WingText(
            setting.name,
            ClickGuiTheme.text,
            Modifier.align(Alignment.CenterStart).padding(start = 4.dp, end = 20.dp)
        )
        if (showValue) {
            WingText(
                hex,
                ClickGuiTheme.textEnabled,
                Modifier.align(Alignment.CenterEnd).padding(end = 20.dp)
            )
        }
    }
}

@Composable
private fun ColorPicker(setting: ColorSetting) {
    var stored by remember(setting) { mutableStateOf(ColorMath.rgbToHsv(setting.value)) }
    var drag by remember(setting) { mutableStateOf(PickerDrag.NONE) }

    // The stored HSV keeps the hue while the color is gray or black. It is
    // ignored once something else has changed the setting.
    fun current(): Hsv {
        val matches = ColorMath.hsvToRgb(stored.hue, stored.saturation, stored.value) == setting.value
        return if (matches) stored else ColorMath.rgbToHsv(setting.value)
    }

    fun apply(hsv: Hsv) {
        stored = hsv
        setting.set(ColorMath.hsvToRgb(hsv.hue, hsv.saturation, hsv.value))
    }

    fun update(mouse: WingMouse) {
        val width = mouse.width.roundToInt()
        val size = wheelSize(width)
        val left = (width - size) / 2
        val hsv = current()

        when (drag) {
            PickerDrag.WHEEL -> {
                val radius = size / 2f
                val dx = (mouse.x - (left + radius)) / radius
                val dy = (mouse.y - (PICKER_TOP_PADDING + radius)) / radius
                val distance = sqrt(dx * dx + dy * dy)
                val hue = if (distance > 0.0001f) ((atan2(dx, -dy) / TAU) + 1f) % 1f else hsv.hue
                apply(Hsv(hue, distance.coerceIn(0f, 1f), hsv.value))
            }

            PickerDrag.VALUE -> {
                val fraction = (mouse.x - left) / (size - 1).coerceAtLeast(1)
                apply(Hsv(hsv.hue, hsv.saturation, fraction.coerceIn(0f, 1f)))
            }

            PickerDrag.NONE -> Unit
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth.value.roundToInt()

        Box(
            Modifier.fillMaxWidth()
                .height(pickerHeight(width).dp)
                .wingMouse(
                    onDrag = ::update,
                    onRelease = { drag = PickerDrag.NONE }
                ) { press ->
                    if (press.secondary) return@wingMouse false

                    val size = wheelSize(press.width.roundToInt())
                    val left = (press.width.roundToInt() - size) / 2
                    val top = PICKER_TOP_PADDING
                    val trackY = top + size + WHEEL_GAP

                    drag = when {
                        press.x >= left - 2 && press.x < left + size + 2 &&
                            press.y >= top - 2 && press.y < top + size + 2 -> PickerDrag.WHEEL

                        press.x >= left - 3 && press.x < left + size + 3 &&
                            press.y >= trackY - 3 &&
                            press.y < trackY + VALUE_TRACK_HEIGHT + 3 -> PickerDrag.VALUE

                        else -> PickerDrag.NONE
                    }
                    update(press)
                    drag != PickerDrag.NONE
                }
                .drawBehind {
                    fill(
                        1f,
                        0f,
                        drawWidth - 1,
                        drawHeight - 1,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.background, 0x66)
                    )
                    drawPicker(current())
                    fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.settingLine)
                }
        )
    }
}

private fun DrawScope.drawPicker(hsv: Hsv) {
    val width = drawWidth.roundToInt()
    val size = wheelSize(width)
    val left = (width - size) / 2
    val radius = size / 2f * density
    val center = Offset((left + size / 2f) * density, (PICKER_TOP_PADDING + size / 2f) * density)

    // Hue runs clockwise from twelve o'clock. Saturation fades to white at the center.
    val hues = (0..6).map { step ->
        Color(ClickGuiTheme.opaque(ColorMath.hsvToRgb(step / 6f, 1f, 1f)))
    }
    rotate(-90f, center) {
        drawCircle(Brush.sweepGradient(hues, center), radius, center)
    }
    drawCircle(
        Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), center, radius),
        radius,
        center
    )

    val angle = hsv.hue * TAU
    val marker = Offset(
        center.x + sin(angle) * hsv.saturation * radius,
        center.y - cos(angle) * hsv.saturation * radius
    )
    val markerRadius = minOf(13, size - 2).coerceAtLeast(7) / 2f * density
    drawCircle(Color.Black, markerRadius * 0.65f, marker, style = Stroke(markerRadius * 0.58f))
    drawCircle(Color.White, markerRadius * 0.65f, marker, style = Stroke(markerRadius * 0.38f))

    val trackX = left.toFloat()
    val trackY = (PICKER_TOP_PADDING + size + WHEEL_GAP).toFloat()
    val trackBottom = trackY + VALUE_TRACK_HEIGHT
    fill(trackX - 1, trackY - 1, trackX + size + 1, trackBottom + 1, 0x80000000.toInt())

    val full = Color(ClickGuiTheme.opaque(ColorMath.hsvToRgb(hsv.hue, hsv.saturation, 1f)))
    drawRect(
        Brush.horizontalGradient(
            listOf(Color.Black, full),
            startX = trackX * density,
            endX = (trackX + size) * density
        ),
        topLeft = Offset(trackX * density, trackY * density),
        size = Size(size * density, VALUE_TRACK_HEIGHT * density)
    )

    val thumbX = trackX + (hsv.value * (size - 1)).roundToInt().coerceIn(0, size - 1)
    fill(thumbX - 1, trackY - 2, thumbX + 2, trackBottom + 2, 0xE0000000.toInt())
    fill(thumbX, trackY - 1, thumbX + 1, trackBottom + 1, 0xFFFFFFFF.toInt())
}
