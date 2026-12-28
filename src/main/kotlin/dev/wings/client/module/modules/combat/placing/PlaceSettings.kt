package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.BlockBreaks
import dev.wings.client.shared.BoxRenderer
import dev.wings.client.shared.BoxStyle
import dev.wings.client.shared.FadingBoxes
import dev.wings.client.shared.PlaceLimit
import dev.wings.client.shared.ServerState
import net.minecraft.client.player.LocalPlayer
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

// Servers that ignore blocks if there are too many count those of all modules, so this does too.
class PlaceLimitGroup(owner: String) : Module(
    name = "Limit",
    description = "Don't place more than the server allows. Counts the blocks of all modules.",
    showKeybind = false,
    configKey = "$owner/Limit"
) {
    private val blocks = setting(NumberSetting("Blocks", 9.0, 1.0, 100.0, 1.0, "", "How many blocks are allowed."))
    private val time = setting(NumberSetting("Time", 310.0, 50.0, 2000.0, 10.0, "ms", "In how much time."))
    private val share = setting(
        NumberSetting(
            "Share", 70.0, 10.0, 100.0, 5.0, "%", "How much Resend and Predict may use, to leave room for new repairs."
        )
    )

    // How many we could still place right now.
    val left: Int
        get() = if (enabled) blocks.value.toInt() - PlaceLimit.count(time.value) else Int.MAX_VALUE

    // Same, but leaves room for more important blocks.
    val shareLeft: Int
        get() {
            if (!enabled) return Int.MAX_VALUE
            return (blocks.value * share.value / 100.0).toInt().coerceAtLeast(1) - PlaceLimit.count(time.value)
        }

    init {
        setEnabled(true)
    }
}

class PlacePredictGroup(owner: String) : Module(
    name = "Predict",
    description = "Place a block again before you even see that it is gone, so there is no gap. Sends more packets.",
    showKeybind = false,
    configKey = "$owner/Predict"
) {
    private val start = setting(
        NumberSetting("Start", 70.0, 10.0, 100.0, 5.0, "%", "How far a player has to be with mining your block.")
    )
    private val breaks = setting(
        NumberSetting("Breaks", 2.0, 1.0, 10.0, 1.0, "", "Also start once a block was broken this often in a row.")
    )
    private val time = setting(
        NumberSetting("Time", 1.0, 0.1, 5.0, 0.1, "s", "How long to keep trying if the block doesn't break.")
    )

    // Our blocks need half of the ping to arrive, and what we know is that old too.
    fun expectsBreak(self: LocalPlayer, pos: BlockPos): Boolean {
        if (!enabled) return false
        val longest = time.value * 1000.0
        return BlockBreaks.isMined(pos, start.value / 100.0, ServerState.ping(self).toDouble(), longest) ||
            BlockBreaks.isBrokenOften(pos, breaks.value.toInt(), longest)
    }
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
