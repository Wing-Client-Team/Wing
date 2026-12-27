package dev.wings.client.module.modules.combat

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

// Guesses where players will be in a few ticks.
object CrystalPrediction {
    private const val MAX_TICKS = 8
    private const val WALK_SPEED = 0.2873
    private const val SNEAK_SPEED = WALK_SPEED * 0.3
    private const val TOP_SPEED = WALK_SPEED * 1.4 + 0.2
    private const val STANDING_SPEED = WALK_SPEED * 0.2
    private const val GROUND_FALL = -0.0784

    private val paths = ConcurrentHashMap<Int, List<AABB>>()

    fun startTick() = paths.clear()

    // The search can't look up entities, so do this part for it.
    fun prepare(players: List<Player>) {
        if (CrystalExtrapolation.enabled) players.forEach { path(it) }
    }

    // The hitbox to use for damage.
    fun box(player: Player): AABB {
        return if (CrystalExtrapolation.enabled) path(player)[ticks(player)] else serverBox(player)
    }

    // The hitbox at the last position the server told us.
    fun serverBox(player: Player): AABB {
        if (player is LocalPlayer) return player.boundingBox
        return player.boundingBox.move(player.positionCodec.base.subtract(player.position()))
    }

    // Hitboxes for now and each of the next ticks.
    fun path(player: Player): List<AABB> = paths.getOrPut(player.id) { predict(player) }

    fun ticks(player: Player): Int {
        val fixed = CrystalExtrapolation.ticks.value.toInt()
        if (fixed > 0) return fixed
        val kilometersPerHour = motion(player).horizontalDistance() * 20.0 * 3.6
        return when {
            kilometersPerHour < 3.0 -> 0
            kilometersPerHour <= 10.0 -> 1
            kilometersPerHour <= 20.0 -> 3
            kilometersPerHour <= 30.0 -> 4
            else -> 5
        }
    }

    private fun motion(player: Player): Vec3 = player.position().subtract(player.xo, player.yo, player.zo)

    private fun predict(player: Player): List<AABB> {
        val motion = motion(player)
        val speed = motion.horizontalDistance()
        val moving = speed >= STANDING_SPEED
        if (!moving && abs(motion.y) < 0.1) return List(MAX_TICKS + 1) { player.boundingBox }

        val slowest = if (player.isCrouching) SNEAK_SPEED else WALK_SPEED
        val scale = if (moving) speed.coerceIn(slowest, TOP_SPEED) / speed else 0.0
        val jumping = motion.y > 0.0 && !player.level().noCollision(player, player.boundingBox.move(0.0, -0.1, 0.0))
        var fall = if (jumping) GROUND_FALL else motion.y
        val boxes = mutableListOf(player.boundingBox)
        repeat(MAX_TICKS) {
            val box = boxes.last()
            val onGround = !player.level().noCollision(player, box.move(0.0, -0.01, 0.0))
            fall = if (onGround && fall <= 0.0) GROUND_FALL else (fall - 0.08) * 0.98
            val step = Vec3(motion.x * scale, fall, motion.z * scale)
            boxes += box.move(Entity.collideBoundingBox(player, step, box, player.level(), emptyList()))
        }
        return boxes
    }
}
