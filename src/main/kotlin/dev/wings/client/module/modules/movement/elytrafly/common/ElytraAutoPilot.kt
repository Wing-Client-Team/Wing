package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input

object ElytraAutoPilot {
    // Holds forward while gliding, if Auto Pilot is on.
    fun input(player: LocalPlayer, keys: Input): Input? {
        if (!ElytraFly.autoPilot.value || !player.isFallFlying) return null
        return Input(true, false, keys.left(), keys.right(), keys.jump(), keys.shift(), true)
    }
}
