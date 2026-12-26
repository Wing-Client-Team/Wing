package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object BoostFlight : ElytraFlight {
    override fun onTick(player: LocalPlayer) {
        if (player.isFallFlying && player.input.keyPresses.forward()) ElytraRockets.use(player)
    }

    override fun adjustMovement(player: LocalPlayer, movement: Vec3): Vec3 {
        if (!player.input.keyPresses.forward()) return movement
        val speed = hypot(movement.x, movement.z)
        val limit = ElytraBoost.limit.value / ElytraFly.TICKS_PER_SECOND
        if (speed >= limit) return movement

        val step = minOf(ElytraBoost.power.value / (ElytraFly.TICKS_PER_SECOND * ElytraFly.TICKS_PER_SECOND), limit - speed)
        val yaw = Math.toRadians(player.yRot.toDouble())
        return movement.add(-sin(yaw) * step, 0.0, cos(yaw) * step)
    }

    override fun forcedInput(player: LocalPlayer, keys: Input): Input? = ElytraAutoPilot.input(player, keys)
}
