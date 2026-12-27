package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

// Direct velocity flight. Subclasses only choose where to head.
abstract class SteeredFlight : ElytraFlight {
    private var velocityX = 0.0
    private var velocityZ = 0.0

    // Horizontal direction of any length, or zero to stop.
    protected abstract fun direction(player: LocalPlayer, keys: Input): Pair<Double, Double>

    override fun onGlideEnd() {
        velocityX = 0.0
        velocityZ = 0.0
    }

    override fun onServerCorrection(player: LocalPlayer) = onGlideEnd()

    override fun adjustMovement(player: LocalPlayer, movement: Vec3): Vec3 {
        // Reading the player's input, not the keybinds, respects open screens and Freecam.
        val keys = player.input.keyPresses
        val threat = if (ElytraAvoid.enabled) nearestThreat(player) else null
        var (targetX, targetZ) = if (threat != null) {
            (player.x - threat.x) to (player.z - threat.z)
        } else {
            direction(player, keys)
        }

        val length = hypot(targetX, targetZ)
        if (length > 0.0) {
            val scale = ElytraSpeed.max.value / ElytraFly.TICKS_PER_SECOND / length
            targetX *= scale
            targetZ *= scale
        }

        val step = ElytraSpeed.accel.value / (ElytraFly.TICKS_PER_SECOND * ElytraFly.TICKS_PER_SECOND)
        // Jump straight to the start speed, then accelerate from there.
        val start = minOf(ElytraSpeed.start.value, ElytraSpeed.max.value) / ElytraFly.TICKS_PER_SECOND
        if (step > 0.0 && length > 0.0 && hypot(velocityX, velocityZ) < start) {
            velocityX = targetX * start * ElytraFly.TICKS_PER_SECOND / ElytraSpeed.max.value
            velocityZ = targetZ * start * ElytraFly.TICKS_PER_SECOND / ElytraSpeed.max.value
        }

        val changeX = targetX - velocityX
        val changeZ = targetZ - velocityZ
        val change = hypot(changeX, changeZ)
        val part = if (step <= 0.0 || change <= step) 1.0 else step / change
        velocityX += changeX * part
        velocityZ += changeZ * part

        var y = when {
            keys.jump() && !keys.shift() -> ElytraSpeed.up.value
            keys.shift() && !keys.jump() -> -ElytraSpeed.down.value
            else -> -ElytraSpeed.fall.value
        } / ElytraFly.TICKS_PER_SECOND

        if (ElytraHeight.enabled && y > 0.0) {
            y = minOf(y, maxOf(0.0, ElytraHeight.maxY.value - player.y))
        }
        if (ElytraAntiSlam.enabled && y < 0.0) {
            y = softenLanding(player, y)
        }

        if (isBlocked(player, velocityX, velocityZ)) {
            velocityX = 0.0
            velocityZ = 0.0
        }
        return Vec3(velocityX, y, velocityZ)
    }

    private fun softenLanding(player: LocalPlayer, y: Double): Double {
        val level = player.level()
        val reach = ElytraAntiSlam.range.value.toInt()
        val clearance = (1..reach).firstOrNull { distance ->
            !level.noCollision(player, player.boundingBox.move(0.0, -distance.toDouble(), 0.0))
        } ?: return y

        // Never slower than 4 blocks per second, so that you can still land.
        val slowest = 4.0 / ElytraFly.TICKS_PER_SECOND
        val limit = maxOf(slowest, abs(y) * (clearance - 1) / reach)
        return maxOf(y, -limit)
    }

    private fun nearestThreat(player: LocalPlayer): Player? = player.level().players()
        .filter { other -> other !== player && !other.isSpectator && player.distanceTo(other) <= ElytraAvoid.radius.value }
        .minByOrNull { other -> player.distanceTo(other) }

    private fun isBlocked(player: LocalPlayer, x: Double, z: Double): Boolean {
        val level = player.level()
        if (ElytraSafety.unloaded.value) {
            val chunkX = floor(player.x + x).toInt() shr 4
            val chunkZ = floor(player.z + z).toInt() shr 4
            if (!level.chunkSource.hasChunk(chunkX, chunkZ)) return true
        }
        if (x == 0.0 && z == 0.0) return false
        // Checking once per tick would skip thin walls, since one tick can cover several blocks.
        val ticks = ElytraSafety.crash.value
        val steps = ceil(hypot(x, z) * ticks / CRASH_CHECK_STEP).toInt()
        return (1..steps).any { step ->
            val ahead = ticks * step / steps
            !level.noCollision(player, player.boundingBox.move(x * ahead, 0.0, z * ahead))
        }
    }

    private companion object {
        // Blocks between checks. Less than the player's width (0.6), so that no wall fits in between.
        const val CRASH_CHECK_STEP = 0.5
    }
}
