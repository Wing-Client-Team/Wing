package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.NumberSetting

object ElytraPitch40 : Module(
    name = "Pitch40",
    description = "Dive and climb autopilot.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Pitch40"
) {
    val depth = setting(NumberSetting("Depth", 60.0, 20.0, 200.0, 5.0, "b", "Height to lose before pulling up."))
    val dive = setting(NumberSetting("Dive", 37.72, 10.0, 60.0, 0.01, "°", "Downward angle while diving."))
    val climb = setting(NumberSetting("Climb", -54.77, -70.0, -20.0, 0.01, "°", "Steepest angle while climbing."))
    val pullUp = setting(NumberSetting("Pull Up", 5.45, 1.0, 15.0, 0.01, "°", "Degrees per tick when pulling up."))
    val ease = setting(NumberSetting("Ease", 0.9, 0.1, 5.0, 0.01, "°", "Degrees per tick when levelling into a dive."))
}
