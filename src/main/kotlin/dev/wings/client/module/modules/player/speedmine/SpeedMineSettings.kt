package dev.wings.client.module.modules.player

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting

enum class MineFilter { ANY, WHITELIST, BLACKLIST }

enum class MineRebreak { NONE, FAST, INSTANT }

enum class MineSwap { NONE, NORMAL, SILENT }

enum class MineEfficiency { OFF, EARLY, TICK, SLOW }

enum class MineBox { PLAIN, IN, OUT }

enum class MineColor { PROGRESS, CUSTOM }

// A group of Speed Mine settings.
abstract class SpeedMineGroup(
    name: String,
    description: String,
    toggleable: Boolean = false,
    default: Boolean = false
) : Module(
    name = name,
    description = description,
    toggleable = toggleable,
    showKeybind = false,
    configKey = "Speed Mine/$name"
) {
    init {
        setEnabled(default)
    }

    protected fun toggle(name: String, default: Boolean, description: String) =
        setting(BooleanSetting(name, default, description))

    protected fun number(
        name: String, default: Double, min: Double, max: Double, step: Double, unit: String, description: String
    ) = setting(NumberSetting(name, default, min, max, step, unit, description))
}

object MineRebreakGroup : SpeedMineGroup("Rebreak", "What to do when a block is placed there again.") {
    val mode = setting(
        EnumSetting(
            "Mode", MineRebreak.NONE, MineRebreak.entries,
            "Fast: start mining the next block early. Instant: break it at once."
        )
    )
    val assistant = toggle("Assistant", false, "Break obsidian near players only once a crystal is next to it.")
    val instantDelay = number("Instant Delay", 0.0, 0.0, 2.0, 0.1, "s", "Wait this long before breaking it again.")
        .apply { visibleIf = { isInstant } }
    val clickReset = toggle("Click Reset", true, "Click the block again to stop mining it.")
    val holdingBest = toggle("Holding Best", false, "Only break again while you hold your fastest tool.")
        .apply { visibleIf = { isInstant } }

    val predict = toggle(
        "Predict", false,
        "Break the next block before you even see it, so ping doesn't matter. Sends more packets. Not with Rotate."
    ).apply { visibleIf = { isInstant } }

    val isInstant: Boolean
        get() = mode.value == MineRebreak.INSTANT
}

object MineSwapGroup : SpeedMineGroup("Auto Swap", "Switch to your fastest tool.") {
    val mode = setting(
        EnumSetting(
            "Mode", MineSwap.NONE, MineSwap.entries,
            "Normal: switch when you click. Silent: only switch for a moment to break the block."
        )
    )
    val swapBack = toggle("Swap Back", false, "Normal: go back to your item afterwards.")
    val efficiency = setting(
        EnumSetting(
            "1.21", MineEfficiency.EARLY, MineEfficiency.entries,
            "Servers since 1.21 notice Efficiency late. " +
                "Early: take the tool out a tick early. Tick: hold it longer, for Damage 1. Slow: ignore Efficiency."
        )
    ).apply { visibleIf = { isSilent } }
    val alternative = toggle("Alternative", false, "Swap items instead of slots. Also finds tools in your inventory.")
        .apply { visibleIf = { isSilent } }
    val swapReset = toggle("Swap Reset", true, "Start over when you switch slots, as some servers do.")
        .apply { visibleIf = { usesInventory } }

    val isSilent: Boolean
        get() = mode.value == MineSwap.SILENT

    val isEarly: Boolean
        get() = isSilent && efficiency.value == MineEfficiency.EARLY

    val usesInventory: Boolean
        get() = isSilent && alternative.value
}

object MineRotateGroup : SpeedMineGroup("Rotate", "Look at the block to break it.", toggleable = true) {
    val limit = number("Limit", 0.9, 0.0, 1.0, 0.01, "", "Look once this much is mined. 1: always look.")
}

object MineRenderGroup : SpeedMineGroup("Render", "Show the block you mine.", toggleable = true, default = true) {
    val lineWidth = number("Line Width", 1.0, 0.0, 5.0, 0.1, "x", "Width of the lines.")
    val box = setting(
        EnumSetting("Box", MineBox.OUT, MineBox.entries, "In: the box shrinks. Out: the box grows.")
    )
    val air = toggle("Air", false, "Keep showing the box after the block broke.")
        .apply { visibleIf = { MineRebreakGroup.isInstant } }
    val fade = toggle("Fade", false, "Fade out after the block broke.")
        .apply { visibleIf = { MineRebreakGroup.isInstant && !air.value } }
    val color = setting(
        EnumSetting("Color", MineColor.PROGRESS, MineColor.entries, "Progress: red, then green when almost done.")
    )
    val fill = setting(ColorSetting("Fill", 0xBD99FF, "Color of the box.")).apply { visibleIf = ::isCustom }
    val fillOpacity = number("Fill Opacity", 6.0, 0.0, 100.0, 1.0, "%", "Opacity of the box.")
        .apply { visibleIf = ::isCustom }
    val outline = setting(ColorSetting("Outline", 0xBD99FF, "Color of the lines.")).apply { visibleIf = ::isCustom }
    val outlineOpacity = number("Line Opacity", 76.0, 0.0, 100.0, 1.0, "%", "Opacity of the lines.")
        .apply { visibleIf = ::isCustom }

    private fun isCustom(): Boolean = color.value == MineColor.CUSTOM
}
