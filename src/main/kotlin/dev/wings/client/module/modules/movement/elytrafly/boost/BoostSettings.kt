package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.NumberSetting

object ElytraBoost : Module(
    name = "Boost",
    description = "Extra speed while gliding.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Boost"
) {
    val power = setting(NumberSetting("Power", 10.0, 1.0, 60.0, 1.0, " b/s²", "Extra acceleration while holding forward."))
    val limit = setting(NumberSetting("Limit", 40.0, 10.0, 100.0, 1.0, " b/s", "Stop boosting at this speed."))
}
