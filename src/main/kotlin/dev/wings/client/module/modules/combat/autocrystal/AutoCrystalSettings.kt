package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting

enum class CrystalSequential { NONE, STRICT, STRONG }

enum class CrystalInstant { ALWAYS, STRICT, NONE }

enum class CrystalWeakness { NONE, NORMAL, SILENT }

enum class CrystalSwapMode { NONE, NORMAL, SILENT }

enum class CrystalSilentMode { NORMAL, ALTERNATIVE, PICK }

enum class CrystalMultipoint { FAST, X2, X4, X8 }

// A group of Auto Crystal settings.
abstract class CrystalGroup(
    name: String,
    description: String,
    toggleable: Boolean = false,
    default: Boolean = false
) : Module(
    name = name,
    description = description,
    toggleable = toggleable,
    showKeybind = false,
    configKey = "Auto Crystal/$name"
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

object CrystalPlace : CrystalGroup("Place", "Place crystals.", toggleable = true, default = true) {
    val delay = number("Delay", 0.0, 0.0, 1000.0, 10.0, "ms", "Time between placing crystals.")
    val range = number("Range", 6.0, 0.0, 6.0, 0.1, "b", "How far away to place.")
    val wallRange = number("Wall Range", 6.0, 0.0, 6.0, 0.1, "b", "How far away to place on blocks you can't see.")
    val minDamage = number(
        "Min Damage", 6.0, 0.1, LETHAL, 0.1, "hp", "Least damage to a player. The highest value only places to kill."
    )
    val maxSelf = number("Max Self Damage", 12.0, 0.0, 20.0, 0.1, "hp", "Most damage to you.")
    val damageRatio = number("Damage Ratio", 1.0, 0.0, 3.0, 0.1, "x", "Deal at least this many times your own damage.")
    val sequential = setting(
        EnumSetting(
            "Sequential", CrystalSequential.STRICT, CrystalSequential.entries,
            "Place again right after an instant hit. Strict: once per tick. Strong: every time."
        )
    )
    val oldRules = toggle("1.12", false, "Needs two blocks of air, like in 1.12.")
    val strictDirection = toggle("Strict Direction", false, "Only click sides that face you.")
    val mineIgnore = toggle("Mine Ignore", true, "Treat a block you have almost mined as gone.")
    val limit = toggle("Limit", false, "Wait until no crystal is in the way.")
    val lowerHitBox = toggle("Lower Hit Box", false, "Only needs one block of free space.")
    val smartTrace = toggle("Smart Trace", false, "Use blocks behind walls if there is nothing better.")
    val basePlace = toggle("Base Place", false, "Place obsidian to put crystals on.")
    val air = toggle("Air", false, "Place that obsidian without a block next to it.")
        .apply { visibleIf = { basePlace.value } }

    const val LETHAL = 20.1
}

object CrystalBreak : CrystalGroup("Break", "Hit crystals to blow them up.", toggleable = true, default = true) {
    val delay = number("Delay", 0.0, 0.0, 1000.0, 10.0, "ms", "Time between hits.")
    val factor = number("Factor", 1.0, 1.0, 5.0, 1.0, "", "Also hit crystals that don't exist yet. Above 1 can get you kicked.")
    val range = number("Range", 6.0, 0.0, 6.0, 0.1, "b", "How far away to hit crystals.")
    val wallRange = number("Wall Range", 6.0, 0.0, 6.0, 0.1, "b", "How far away to hit crystals you can't see.")
    val minDamage = number("Min Damage", 3.0, 0.1, 20.0, 0.1, "hp", "Least damage to a player.")
    val maxSelf = number("Max Self Damage", 8.0, 0.0, 20.0, 0.1, "hp", "Most damage to you.")
    val antiSuicide = toggle("Anti Suicide", true, "Never use a crystal that would kill you.")
    val balance = toggle("Balance", true, "Only hit crystals that hurt the player more than you.")
    val resync = toggle("Resync", false, "Stop for a moment when hits don't get through.")
    val inhibit = toggle("Inhibit", true, "Hide crystals you already hit.")
    val instant = setting(
        EnumSetting(
            "Instant", CrystalInstant.ALWAYS, CrystalInstant.entries,
            "Hit crystals the moment they appear. Strict: not twice in a row in the same spot."
        )
    )
    val await = toggle("Await", true, "After an instant hit, wait for the server before normal hits.")
    val ticksExisted = number("Ticks Existed", 2.0, 0.0, 40.0, 1.0, "t", "Age of a crystal before a normal hit.")
    val weakness = setting(
        EnumSetting(
            "Weakness", CrystalWeakness.NONE, CrystalWeakness.entries,
            "Switch to a sword while you have Weakness. Silent: and switch back afterwards."
        )
    )
}

object CrystalRotate : CrystalGroup("Rotate", "Look at crystals for the server.", toggleable = true) {
    val place = toggle("Place", true, "Look where you place.")
    val hit = toggle("Break", true, "Look at what you hit.")
}

object CrystalFacePlace : CrystalGroup("Face Place", "Finish weak players with little damage.", toggleable = true) {
    val health = number("Health", 4.0, 0.0, 36.0, 0.5, "hp", "Start at this much health.")
    val armor = number("Armor Threshold", 10.0, 0.0, 100.0, 1.0, "%", "Start when a piece of armor has this much durability left.")
    val damageSync = toggle("Damage Sync", false, "Place weak crystals only twice a second.")
}

object CrystalExtrapolation : CrystalGroup(
    "Extrapolation", "Guess where players will be.", toggleable = true, default = true
) {
    val ticks = number("Ticks", 4.0, 0.0, 8.0, 1.0, "t", "How far to look ahead. 0 depends on their speed.")
    val draw = toggle("Draw", false, "Draw the path.")
}

object CrystalRender : CrystalGroup("Render", "Show where crystals are placed.", toggleable = true, default = true) {
    val fill = setting(ColorSetting("Fill", 0xBD99FF, "Color of the box."))
    val fillOpacity = number("Fill Opacity", 26.0, 0.0, 100.0, 1.0, "%", "Opacity of the box.")
    val outline = setting(ColorSetting("Outline", 0xBD99FF, "Color of the lines."))
    val outlineOpacity = number("Line Opacity", 79.0, 0.0, 100.0, 1.0, "%", "Opacity of the lines.")
    val lineWidth = number("Line Width", 1.0, 0.1, 3.0, 0.1, "x", "Width of the lines.")
    val fade = toggle("Fade", true, "Fade out slowly.")
    val multiFade = toggle("Multi Fade", false, "Show several boxes at once.").apply { visibleIf = { fade.value } }
    val fadeTime = number("Fade Time", 1.0, 0.1, 1.0, 0.1, "s", "How long fading takes.")
        .apply { visibleIf = { fade.value } }
}

object CrystalPause : CrystalGroup("Pause", "When to stop for a moment.") {
    val mining = toggle("Mining", false, "Pause while you mine.")
    val eating = toggle("Eating", false, "Pause while you eat or use an item.")
    val health = number("Health", 4.0, 0.0, 36.0, 0.5, "hp", "Pause below this much health.")
}

object CrystalTargeting : CrystalGroup("Targeting", "Who to attack.") {
    val targetRange = number("Target Range", 12.0, 1.0, 16.0, 0.5, "b", "How far away to look for players.")
    val crystalRange = number("Crystal Range", 8.0, 0.1, 12.0, 0.1, "b", "Longest distance from the player to a crystal.")
    val antiFriendKill = toggle("Anti Friend Kill", false, "Don't use spots that would kill someone on your team.")
    val forceSuicide = toggle("Force Suicide", false, "Attack yourself. Turns off when you die or leave.")
    val ignoreNakeds = toggle("Ignore Nakeds", false, "Ignore players without armor.")
    val assumeBestArmor = toggle("Assume Best Armor", false, "Expect the best enchantments on everyone.")
    val assumeInvincibility = toggle("Assume Invincibility", false, "Expect players who just joined to be invincible.")
    val self = toggle("Self", true, "Expect the same for you after you spawn.")
        .apply { visibleIf = { assumeInvincibility.value } }
    val timeout = number("Timeout", 0.0, 0.0, 4.0, 0.1, "s", "How long that lasts.")
        .apply { visibleIf = { assumeInvincibility.value } }
}

object CrystalMisc : CrystalGroup("Misc", "Switching items and other things.") {
    val autoSwap = setting(
        EnumSetting(
            "Auto Swap", CrystalSwapMode.NONE, CrystalSwapMode.entries,
            "Normal: switch to crystals. Silent: switch and go straight back."
        )
    )
    val silent = setting(
        EnumSetting(
            "Silent", CrystalSilentMode.NORMAL, CrystalSilentMode.entries,
            "Normal: from the hotbar. Alternative and Pick: also from the inventory."
        )
    ).apply { visibleIf = { autoSwap.value == CrystalSwapMode.SILENT } }
    val swapBack = toggle("Swap Back", true, "Go back to your item when there is nothing to place.")
        .apply { visibleIf = { autoSwap.value == CrystalSwapMode.NORMAL } }
    val strictTiming = toggle("Strict Timing", false, "Rest for a tick after each silent switch.")
        .apply { visibleIf = { autoSwap.value == CrystalSwapMode.SILENT } }
    val swapDelay = number("Swap Delay", 0.0, 0.0, 10.0, 1.0, "t", "Don't switch this soon after you switched yourself.")
        .apply { visibleIf = { autoSwap.value == CrystalSwapMode.NORMAL } }
    val swapPenalty = number("Swap Penalty", 0.0, 0.0, 10.0, 1.0, "t", "Don't place or hit this soon after you switched.")
    val multipoint = setting(
        EnumSetting(
            "Multipoint", CrystalMultipoint.FAST, CrystalMultipoint.entries,
            "How many points of a block to check when looking for walls."
        )
    )
    val hitBoxFix = toggle("Hit Box Fix", false, "Treat other players as slightly wider.")
}
