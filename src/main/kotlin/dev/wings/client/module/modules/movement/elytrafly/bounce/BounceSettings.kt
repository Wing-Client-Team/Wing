package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting

enum class BounceYawLock {
    OFF,
    SNAP_45,
    CUSTOM
}

object ElytraBounce : Module(
    name = "Bounce",
    description = "Bouncing along flat ground.",
    toggleable = false,
    showKeybind = false,
    configKey = "Elytra Fly/Bounce"
) {
    val autoJump = setting(BooleanSetting("Auto Jump", true, "Off: bounce only while you hold jump."))
    val autoRun = setting(BooleanSetting("Auto Run", true, "Hold forward for you."))
    val airSprint = setting(BooleanSetting("Air Sprint", false, "Keep sprinting mid-glide. Some servers set you back."))
    val pitch = setting(NumberSetting("Pitch", 75.0, 0.0, 90.0, 0.5, "°", "How far down you look."))
    val yaw = setting(
        EnumSetting("Yaw", BounceYawLock.SNAP_45, BounceYawLock.entries, "How your heading is held.")
    )
    val angle = setting(NumberSetting("Angle", 0.0, -180.0, 180.0, 1.0, "°", "Heading to hold."))
        .apply { visibleIf = { yaw.value == BounceYawLock.CUSTOM } }
    val pause = setting(NumberSetting("Pause", 10.0, 0.0, 100.0, 1.0, "t", "Ticks to pause after the server moves you back."))
}
