package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import kotlin.math.cos
import kotlin.math.sin

object ControlFlight : SteeredFlight() {
    override fun direction(player: LocalPlayer, keys: Input): Pair<Double, Double> {
        val forward = axis(keys.forward(), keys.backward())
        val strafe = axis(keys.right(), keys.left())
        if (forward == 0.0 && strafe == 0.0) return 0.0 to 0.0

        val yaw = Math.toRadians(player.yRot.toDouble())
        return (-sin(yaw) * forward - cos(yaw) * strafe) to (cos(yaw) * forward - sin(yaw) * strafe)
    }

    override fun forcedInput(player: LocalPlayer, keys: Input): Input? = ElytraAutoPilot.input(player, keys)

    private fun axis(positive: Boolean, negative: Boolean): Double =
        (if (positive) 1.0 else 0.0) - (if (negative) 1.0 else 0.0)
}
