package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

    // A decimal setting that snaps to step and renders as a slider in the ClickGUI.
class NumberSetting(
    name: String,
    defaultValue: Double,
    val minimum: Double,
    val maximum: Double,
    val step: Double = 0.1,
    val suffix: String = "",
    description: String = "",
    val logarithmic: Boolean = false,
    configKey: String = name
) : Setting<Double>(name, defaultValue, description, configKey) {
    init {
        require(maximum >= minimum) { "maximum must be at least minimum" }
        require(step > 0.0) { "step must be positive" }
        set(defaultValue)
    }

    override fun set(newValue: Double) {
        super.set(snap(newValue.coerceIn(minimum, maximum)))
    }

    val fraction: Double
        get() {
            if (logarithmic && minimum > 0.0 && maximum > minimum) {
                return ln(value / minimum) / ln(maximum / minimum)
            }
            val range = maximum - minimum
            return if (range <= 0.0) 0.0 else (value - minimum) / range
        }

    fun setFromFraction(fraction: Double) {
        val clamped = fraction.coerceIn(0.0, 1.0)
        if (logarithmic && minimum > 0.0 && maximum > minimum) {
            val ratio = (maximum / minimum).pow(clamped)
            set(minimum * ratio)
            return
        }
        set(minimum + (maximum - minimum) * clamped)
    }

    fun displayValue(): String {
        val decimals = when {
            step >= 1.0 -> 0
            step >= 0.1 -> 1
            step >= 0.01 -> 2
            else -> 3
        }
        return String.format(Locale.ROOT, "%.${decimals}f%s", value, suffix)
    }

    private fun snap(newValue: Double): Double {
        if (step <= 0.0) {
            return newValue
        }
        val steps = ((newValue - minimum) / step).roundToLong()
        return (minimum + steps * step)
            .coerceIn(minimum, maximum)
            .let { roundToPrecision(it) }
    }

    private fun roundToPrecision(number: Double): Double {
        val decimals = when {
            step >= 1.0 -> 0
            step >= 0.1 -> 1
            step >= 0.01 -> 2
            else -> 3
        }
        val scale = Math.pow(10.0, decimals.toDouble())
        return (number * scale).roundToLong() / scale
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(value)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { set(it.asDouble) }
    }
}