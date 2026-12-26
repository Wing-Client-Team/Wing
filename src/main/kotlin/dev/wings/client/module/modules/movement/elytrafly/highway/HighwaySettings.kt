package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.EnumSetting

enum class HighwayHeading {
    OUT,
    IN
}

object ElytraHighway : Module(
    name = "Highway",
    description = "Highway flight.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Highway"
) {
    val heading = setting(
        EnumSetting("Heading", HighwayHeading.OUT, HighwayHeading.entries, "Away from 0,0 or towards it.")
    )
}
