package dev.wings.client.module.modules.combat

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

// Guesses where players will be in a few ticks.
object CrystalPrediction {
    private const val MAX_TICKS = 8
    private const val WALK_SPEED = 0.2873
    private const val SNEAK_SPEED = WALK_SPEED * 0.3
    private const val TOP_SPEED = WALK_SPEED * 1.4 + 0.2
    private const val STANDING_SPEED = WALK_SPEED * 0.2
    private const val GROUND_FALL = -0.0784

    // Replaced as a whole, as the search reads it in the background.
    @Volatile
    private var paths = emptyMap<Int, List<AABB>>()

    fun reset() {
        paths = emptyMap()
    }

    // Called every frame, as other players keep moving between our ticks.
    fun update(players: List<Player>) {
        paths = if (CrystalExtrapolation.enabled) players.associate { it.id to predict(it) } else emptyMap()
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

    // Hitboxes after each of the next ticks, so the first one is already a tick ahead.
    fun path(player: Player): List<AABB> = paths[player.id] ?: standStill(player)

    private fun standStill(player: Player): List<AABB> = List(MAX_TICKS + 1) { serverBox(player) }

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
        if (!moving && abs(motion.y) < 0.1) return standStill(player)

        val slowest = if (player.isCrouching) SNEAK_SPEED else WALK_SPEED
        val scale = if (moving) speed.coerceIn(slowest, TOP_SPEED) / speed else 0.0
        val jumping = motion.y > 0.0 && !player.level().noCollision(player, player.boundingBox.move(0.0, -0.1, 0.0))
        var fall = if (jumping) GROUND_FALL else motion.y
        var box = serverBox(player)
        return List(MAX_TICKS + 1) {
            val onGround = !player.level().noCollision(player, box.move(0.0, -0.01, 0.0))
            fall = if (onGround && fall <= 0.0) GROUND_FALL else (fall - 0.08) * 0.98
            val step = Vec3(motion.x * scale, fall, motion.z * scale)
            box = box.move(Entity.collideBoundingBox(player, step, box, player.level(), emptyList()))
            box
        }
    }
}
