package dev.wings.client.module.modules.combat

import dev.wings.client.shared.MovementPrediction
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB

// Guesses where players will be, as far ahead as Extrapolation says.
object CrystalPrediction {
    // Replaced as a whole, as the search reads it in the background.
    @Volatile
    private var paths = emptyMap<Int, List<AABB>>()

    fun reset() {
        paths = emptyMap()
    }

    // Called every frame, as other players keep moving between our ticks.
    fun update(players: List<Player>) {
        paths = if (CrystalExtrapolation.enabled) players.associate { it.id to MovementPrediction.predict(it) } else emptyMap()
    }

    // The hitbox to use for damage.
    fun box(player: Player): AABB {
        return if (CrystalExtrapolation.enabled) path(player)[ticks(player)] else MovementPrediction.serverBox(player)
    }

    // Hitboxes after each of the next ticks, so the first one is already a tick ahead.
    fun path(player: Player): List<AABB> = paths[player.id] ?: MovementPrediction.standStill(player)

    fun ticks(player: Player): Int {
        val fixed = CrystalExtrapolation.ticks.value.toInt()
        if (fixed > 0) return fixed
        val kilometersPerHour = MovementPrediction.motion(player).horizontalDistance() * 20.0 * 3.6
        return when {
            kilometersPerHour < 3.0 -> 0
            kilometersPerHour <= 10.0 -> 1
            kilometersPerHour <= 20.0 -> 3
            kilometersPerHour <= 30.0 -> 4
            else -> 5
        }
    }
}
