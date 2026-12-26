package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting

object ElytraFireworks : Module(
    name = "Fireworks",
    description = "Use rockets while boosting or climbing.",
    showKeybind = false,
    configKey = "Elytra Fly/Fireworks"
) {
    val delay = setting(NumberSetting("Delay", 3.0, 0.5, 10.0, 0.5, "s", "Time between rockets."))
}

object ElytraRestock : Module(
    name = "Restock",
    description = "Keep rockets stocked in one hotbar slot.",
    showKeybind = false,
    configKey = "Elytra Fly/Restock"
) {
    val slot = setting(NumberSetting("Slot", 9.0, 1.0, 9.0, 1.0, "", "Hotbar slot for rockets."))
}

object ElytraDurability : Module(
    name = "Durability",
    description = "Look after your elytra.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Durability"
) {
    val min = setting(NumberSetting("Min", 10.0, 0.0, 100.0, 1.0, "", "Stop helping when the elytra is this worn. 0 is off."))
    val replace = setting(BooleanSetting("Replace", true, "Swap in a fresh elytra when yours is worn."))
}
