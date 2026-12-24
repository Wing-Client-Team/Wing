package dev.wings.client.module.modules.render

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.NumberSetting
import kotlin.math.roundToInt

object BlockSelection : Module(
    name = "Block Selection",
    description = "Customizes the block outline and adds an optional fill.",
    category = ModuleTags.RENDER
) {
    val outlineColor = setting(
        ColorSetting(
            name = "Line Color",
            defaultValue = 0xC794F4,
            description = "Color of the block selection outline."
        )
    )

    val outlineOpacity = setting(
        NumberSetting(
            name = "Line Opacity",
            defaultValue = 100.0,
            minimum = 0.0,
            maximum = 100.0,
            step = 1.0,
            suffix = "%",
            description = "Opacity of the block selection outline."
        )
    )

    val outlineThickness = setting(
        NumberSetting(
            name = "Line Width",
            defaultValue = 1.0,
            minimum = 0.5,
            maximum = 5.0,
            step = 0.1,
            suffix = "x",
            description = "Line width of the outline relative to the default."
        )
    )

    val fill = setting(
        BooleanSetting(
            name = "Fill",
            defaultValue = false,
            description = "Draws a translucent fill over the selected block shape."
        )
    )

    val fillColor = setting(
        ColorSetting(
            name = "Fill Color",
            defaultValue = 0xC794F4,
            description = "Color of the block selection fill."
        )
    )

    val fillOpacity = setting(
        NumberSetting(
            name = "Fill Opacity",
            defaultValue = 20.0,
            minimum = 0.0,
            maximum = 100.0,
            step = 1.0,
            suffix = "%",
            description = "Opacity of the block selection fill."
        )
    )

    fun outlineArgb(): Int = argb(outlineColor.value, outlineOpacity.value)

    fun fillArgb(): Int = argb(fillColor.value, fillOpacity.value)

    fun outlineWidth(defaultWidth: Float): Float {
        return defaultWidth * outlineThickness.value.toFloat()
    }

    private fun argb(rgb: Int, opacityPercent: Double): Int {
        val alpha = ((opacityPercent.coerceIn(0.0, 100.0) / 100.0) * 255.0)
            .roundToInt()
            .coerceIn(0, 255)
        return (alpha shl 24) or (rgb and 0xFFFFFF)
    }
}
