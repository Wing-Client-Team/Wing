package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting

// Settings shared by Control and Highway.

object ElytraSpeed : Module(
    name = "Speed",
    description = "Flight speeds and acceleration.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Speed"
) {
    val max = setting(NumberSetting("Side", 60.0, 1.0, 300.0, 1.0, " b/s", "Top horizontal speed."))
    val start = setting(NumberSetting("Start", 0.0, 0.0, 100.0, 1.0, " b/s", "Speed you start from when accelerating."))
    val accel = setting(NumberSetting("Accel", 0.0, 0.0, 120.0, 1.0, " b/s²", "How quickly you reach top speed. 0 is instant."))
    val up = setting(NumberSetting("Up", 50.0, 1.0, 60.0, 1.0, " b/s", "Climb speed while holding jump."))
    val down = setting(NumberSetting("Down", 50.0, 1.0, 60.0, 1.0, " b/s", "Descend speed while holding sneak."))
    val fall = setting(NumberSetting("Fall", 0.0, 0.0, 5.0, 0.1, " b/s", "How fast you sink otherwise."))
}

object ElytraAntiSlam : Module(
    name = "Anti Slam",
    description = "Slow your descent near the ground.",
    showKeybind = false,
    configKey = "Elytra Fly/Anti Slam"
) {
    val range = setting(NumberSetting("Range", 10.0, 1.0, 30.0, 1.0, "b", "Where slowing begins, in blocks."))

    init {
        setEnabled(false)
    }
}

object ElytraHeight : Module(
    name = "Height Limit",
    description = "Do not climb above Max Y.",
    showKeybind = false,
    configKey = "Elytra Fly/Height Limit"
) {
    val maxY = setting(NumberSetting("Max Y", 500.0, -64.0, 1000.0, 1.0, "", "Highest Y to climb to."))
}

object ElytraSafety : Module(
    name = "Safety",
    description = "Wall and chunk protection.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Safety"
) {
    val crash = setting(NumberSetting("Crash", 3.0, 0.0, 10.0, 1.0, "t", "Stop before a wall this many ticks ahead. 0 is off."))
    val unloaded = setting(BooleanSetting("Unloaded", true, "Do not fly into unloaded chunks."))
}

object ElytraAvoid : Module(
    name = "Avoid",
    description = "Fly away from nearby players.",
    showKeybind = false,
    configKey = "Elytra Fly/Avoid"
) {
    val radius = setting(NumberSetting("Radius", 30.0, 5.0, 100.0, 1.0, "b", "How close a player may get, in blocks."))
}
