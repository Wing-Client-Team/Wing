package dev.wings.client.module.modules.combat

import dev.wings.client.shared.ServerState
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.min

// The server takes going up for a real jump. For a while, it thinks that we are in the air, even when we tell it that
// we stand on the ground. If anything hurts us then, it sends us the speed of that jump, and we would really jump.
object CriticalsJump {
    private const val GRAVITY = 0.08
    private const val DRAG = 0.98
    private const val TICK_MS = 50.0
    private const val MAX_TICKS = 14

    // Hits push us up by this much at most, if the server thinks that we stand on the ground.
    private const val HIT_PUSH = 0.4
    private const val SAME = 0.002

    // We don't know exactly when the server heard about the jump.
    private const val TOLERANCE = 0.1

    // What the server has in mind, one speed for each tick since the start.
    private val speeds = mutableListOf<Double>()

    // Whether the server may think that we are in the air. It doesn't for a moment after each packet from the ground.
    val isInAir: Boolean
        get() = speeds.isNotEmpty()

    fun reset() = speeds.clear()

    fun start(self: LocalPlayer) {
        speeds.clear()
        speeds += self.getAttributeValue(Attributes.JUMP_STRENGTH) + self.jumpBoostPower
    }

    // Once per tick, before a new jump.
    fun tick() {
        if (speeds.size >= MAX_TICKS) reset()
        if (isInAir) speeds += (speeds.last() - GRAVITY) * DRAG
    }

    // Called by the mixin with the speed the server sends us.
    fun remove(self: LocalPlayer, sent: Vec3): Vec3 {
        if (!isInAir || !self.onGround() || sent.y <= 0.0) return sent
        if (speeds.any { it > 0.0 && abs(sent.y - it) < SAME }) return Vec3(sent.x, 0.0, sent.z)
        val ago = (ServerState.ping(self) / TICK_MS).toInt()
        val left = speeds.getOrNull(speeds.lastIndex - ago)?.takeIf { it > 0.0 } ?: return sent
        // A hit halves the old speed first.
        val hit = HIT_PUSH * (1.0 - self.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE))
        if (abs(sent.y - min(HIT_PUSH, left / 2.0 + hit)) < SAME) return Vec3(sent.x, hit, sent.z)
        // Otherwise, something else pushed us too.
        val y = sent.y - left
        return if (y < -TOLERANCE) sent else Vec3(sent.x, y.coerceAtLeast(0.0), sent.z)
    }
}
