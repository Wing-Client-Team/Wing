package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

object HighwayFlight : SteeredFlight() {
    // Picked once, so that drifting off the line does not change highways.
    private var angleFromCentre: Double? = null

    override fun reset() {
        angleFromCentre = null
        onGlideEnd()
    }

    // Unit-less direction along the highway, pulled back towards its centre line.
    override fun direction(player: LocalPlayer, keys: Input): Pair<Double, Double> {
        val angle = angleFromCentre ?: (round(atan2(player.z, player.x) / (PI / 4)) * (PI / 4))
        angleFromCentre = angle

        val axisX = cos(angle)
        val axisZ = sin(angle)
        val away = ElytraHighway.heading.value == HighwayHeading.OUT
        val along = player.x * axisX + player.z * axisZ
        if (!away && along <= 5.0) return 0.0 to 0.0

        val offset = player.z * axisX - player.x * axisZ
        val correction = (offset / 10.0).coerceIn(-1.0, 1.0)
        val sign = if (away) 1.0 else -1.0
        return (sign * axisX + correction * axisZ) to (sign * axisZ - correction * axisX)
    }
}
