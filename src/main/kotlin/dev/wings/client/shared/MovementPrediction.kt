package dev.wings.client.shared

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

// Guesses where players will be in a few ticks.
object MovementPrediction {
    const val MAX_TICKS = 8
    private const val WALK_SPEED = 0.2873
    private const val SNEAK_SPEED = WALK_SPEED * 0.3
    private const val TOP_SPEED = WALK_SPEED * 1.4 + 0.2
    private const val STANDING_SPEED = WALK_SPEED * 0.2
    private const val GROUND_FALL = -0.0784

    // The hitbox at the last position the server told us.
    fun serverBox(player: Player): AABB {
        if (player is LocalPlayer) return player.boundingBox
        return player.boundingBox.move(player.positionCodec.base.subtract(player.position()))
    }

    fun standStill(player: Player): List<AABB> = List(MAX_TICKS + 1) { serverBox(player) }

    // How far the player moved in the last tick.
    fun motion(player: Player): Vec3 = player.position().subtract(player.xo, player.yo, player.zo)

    // Hitboxes after each of the next ticks, so the first one is already a tick ahead.
    fun predict(player: Player): List<AABB> {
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
