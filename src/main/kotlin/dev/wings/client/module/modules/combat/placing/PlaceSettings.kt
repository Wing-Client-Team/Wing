package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.BoxRenderer
import dev.wings.client.shared.BoxStyle
import dev.wings.client.shared.FadingBoxes
import net.minecraft.core.BlockPos

// The groups of settings that all modules that place blocks have.
class PlaceDisableGroup(owner: String) : Module(
    name = "Auto Disable",
    description = "When to turn off by itself.",
    toggleable = false,
    showKeybind = false,
    configKey = "$owner/Auto Disable"
) {
    val jump = setting(BooleanSetting("Jump", true, "When you jump or get lifted up."))
    val chorus = setting(BooleanSetting("Chorus", false, "When you eat a chorus fruit."))
    val pearl = setting(BooleanSetting("Pearl", false, "When another module throws an ender pearl for you."))
    val rubberBand = setting(BooleanSetting("Rubber Band", false, "When the server moves you a block or more."))
}

class PlaceRenderGroup(owner: String) : Module(
    name = "Render",
    description = "Show where blocks are placed.",
    showKeybind = false,
    configKey = "$owner/Render"
) {
    private val fill = setting(ColorSetting("Fill", 0xBD99FF, "Color of the box."))
    private val fillOpacity = setting(
        NumberSetting("Fill Opacity", 3.1, 0.0, 100.0, 0.1, "%", "Opacity of the box.")
    )
    private val outline = setting(ColorSetting("Outline", 0xBD99FF, "Color of the lines."))
    private val outlineOpacity = setting(
        NumberSetting("Line Opacity", 35.7, 0.0, 100.0, 0.1, "%", "Opacity of the lines.")
    )
    private val lineWidth = setting(NumberSetting("Line Width", 1.0, 0.1, 3.0, 0.1, "x", "Width of the lines."))
    private val fade = setting(BooleanSetting("Fade", true, "Fade out slowly."))
    private val fadeTime = setting(NumberSetting("Fade Time", 1.0, 0.1, 1.0, 0.1, "s", "How long fading takes."))
        .apply { visibleIf = { fade.value } }

    // Stays until everything has faded, even if the module is turned off.
    private val boxes = FadingBoxes(::style) { if (fade.value) fadeTime.value * FADE_LENGTH else 0.0 }

    fun add(pos: BlockPos) {
        if (enabled) boxes.add(pos)
    }

    private fun style() = BoxStyle(
        { opacity -> BoxRenderer.color(fill.value, fillOpacity.value * opacity) },
        { opacity -> BoxRenderer.color(outline.value, outlineOpacity.value * opacity) },
        lineWidth.value
    )

    companion object {
        // Boxes that stay for a whole second would cover up the next ones.
        private const val FADE_LENGTH = 450.0
    }
}
