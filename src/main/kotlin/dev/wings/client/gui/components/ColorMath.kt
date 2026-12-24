package dev.wings.client.gui.components

import kotlin.math.floor

internal data class Hsv(
    val hue: Float,
    val saturation: Float,
    val value: Float
)

// RGB/HSV conversions used by the ClickGUI color palette.
internal object ColorMath {
    fun hsvToRgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 1f) + 1f) % 1f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val sector = h * 6f
        val index = floor(sector).toInt() % 6
        val fraction = sector - floor(sector)

        val p = v * (1f - s)
        val q = v * (1f - s * fraction)
        val t = v * (1f - s * (1f - fraction))

        val r: Float
        val g: Float
        val b: Float
        when (index) {
            0 -> {
                r = v
                g = t
                b = p
            }
            1 -> {
                r = q
                g = v
                b = p
            }
            2 -> {
                r = p
                g = v
                b = t
            }
            3 -> {
                r = p
                g = q
                b = v
            }
            4 -> {
                r = t
                g = p
                b = v
            }
            else -> {
                r = v
                g = p
                b = q
            }
        }

        return (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }

    fun rgbToHsv(rgb: Int): Hsv {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val maximum = maxOf(r, g, b)
        val minimum = minOf(r, g, b)
        val delta = maximum - minimum

        val hue = if (delta <= 1e-6f) {
            0f
        } else {
            val sector = when (maximum) {
                r -> (((g - b) / delta) % 6f + 6f) % 6f
                g -> (b - r) / delta + 2f
                else -> (r - g) / delta + 4f
            }
            sector / 6f
        }
        val saturation = if (maximum <= 0f) 0f else delta / maximum

        return Hsv(
            hue = hue,
            saturation = saturation,
            value = maximum
        )
    }

    private fun channel(component: Float): Int {
        return (component.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
    }
}
