package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.Players

enum class AuraSorting { DISTANCE, CROSSHAIR, HEALTH }

enum class AuraWeapon { NONE, REQUIRE, SWAP }

enum class AuraSwap { NORMAL, SWAP_BACK, SILENT }

enum class AuraMace { NONE, BREACH, DENSITY, SMART }

// A group of Aura settings.
abstract class AuraGroup(name: String, description: String, toggleable: Boolean = false) : Module(
    name = name,
    description = description,
    toggleable = toggleable,
    showKeybind = false,
    configKey = "Aura/$name"
) {
    protected fun toggle(name: String, default: Boolean, description: String) =
        setting(BooleanSetting(name, default, description))

    protected fun number(
        name: String, default: Double, min: Double, max: Double, step: Double, unit: String, description: String
    ) = setting(NumberSetting(name, default, min, max, step, unit, description))
}

object AuraRotate : AuraGroup("Rotate", "Look at the target for the server.", toggleable = true) {
    val limit = number(
        "Limit", 0.0, 0.0, 1.0, 0.05, "",
        "Only look once the hit is charged this much. 0 always looks, 1 only looks when hitting."
    )
}

object AuraRender : AuraGroup("Render", "Draw a box around the target.", toggleable = true) {
    val fill = setting(ColorSetting("Fill", 0xBD99FF, "Color of the box."))
    val fillOpacity = number("Fill Opacity", 27.0, 0.0, 100.0, 1.0, "%", "Opacity of the box.")
    val outline = setting(ColorSetting("Outline", 0xBD99FF, "Color of the lines."))
    val outlineOpacity = number("Line Opacity", 100.0, 0.0, 100.0, 1.0, "%", "Opacity of the lines.")
    val lineWidth = number("Line Width", 1.0, 0.1, 2.0, 0.1, "x", "Width of the lines.")
}

object AuraWeapons : AuraGroup("Weapons", "What to hit with.") {
    val weapon = setting(
        EnumSetting(
            "Weapon", AuraWeapon.REQUIRE, AuraWeapon.entries,
            "Require: only attack while you hold a weapon. Swap: switch to a sword or axe."
        )
    )
    val swap = setting(
        EnumSetting(
            "Swap", AuraSwap.NORMAL, AuraSwap.entries,
            "Normal: keep the weapon. Swap Back: until the target is gone. Silent: only for the hit, which is weaker."
        )
    ).apply { visibleIf = { swaps } }
    val mace = setting(
        EnumSetting(
            "Mace", AuraMace.NONE, AuraMace.entries,
            "Hit with a mace that has this enchantment. Smart: Density when falling, otherwise Breach."
        )
    ).apply { visibleIf = { !isSilent } }
    val lagBack = toggle("Lag Back", false, "After a Density hit, move up just before you land to keep falling.")
        .apply { visibleIf = { !isSilent && mace.value in listOf(AuraMace.DENSITY, AuraMace.SMART) } }
    val pauseEating = toggle("Pause Eating", false, "Don't switch while you eat.").apply { visibleIf = { isSilent } }

    val swaps: Boolean
        get() = weapon.value == AuraWeapon.SWAP

    val isSilent: Boolean
        get() = swaps && swap.value == AuraSwap.SILENT
}

object AuraTargets : AuraGroup("Targets", "What to attack.") {
    val players = toggle("Players", true, "Attack players.")
    val ignoreNakeds = toggle("Ignore Nakeds", false, "Ignore players without armor.")
        .apply { visibleIf = { players.value } }
    val animals = toggle("Animals", false, "Attack animals and villagers.")
    val hostiles = toggle("Hostiles", true, "Attack monsters, and mobs that are angry.")
    val neutrals = toggle("Neutrals", false, "Attack mobs that could get angry, even if they are calm.")
    val crystals = toggle("Crystals", false, "Attack end crystals.")
    val projectiles = toggle("Projectiles", false, "Attack things you can hit back, like fireballs.")
    val ignoreNamed = toggle("Ignore Named", false, "Don't attack mobs with a name tag.")
}
