package dev.wings.client.module.modules.combat

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player

// Measures how long ago something happened, in milliseconds.
class CrystalTimer {
    private var start: Long? = null

    fun restart() {
        start = System.nanoTime()
    }

    // Makes the timer count as finished.
    fun clear() {
        start = null
    }

    fun passed(milliseconds: Double): Boolean {
        return (System.nanoTime() - (start ?: return true)) / 1_000_000.0 >= milliseconds
    }
}

// What Auto Crystal remembers between ticks.
object CrystalState {
    val placeTimer = CrystalTimer()
    val hitTimer = CrystalTimer()
    val baseTimer = CrystalTimer()
    val awaitTimer = CrystalTimer()
    val stuckTimer = CrystalTimer()
    val shulkerTimer = CrystalTimer()

    var target: Player? = null
    var spot: CrystalSpot? = null
    var lastBase: BlockPos? = null
    var lastObsidian: BlockPos? = null

    // Block under the crystal that was hit this tick.
    var hitBase: BlockPos? = null
    var lastInstantBase: BlockPos? = null
    var lastHitId = -1
    var hitsInARow = 0

    // Whether Sequential was used this tick.
    var placedAfterInstant = false

    // Whether the target is standing in dropped obsidian.
    var obsidianOnTarget = false
    val hitIds = LinkedHashSet<Int>()

    // Players the server said have died, before their health was updated.
    val deadIds = HashSet<Int>()

    fun reset() {
        listOf(placeTimer, hitTimer, baseTimer, awaitTimer, stuckTimer, shulkerTimer).forEach { it.clear() }
        target = null
        spot = null
        lastBase = null
        lastObsidian = null
        hitBase = null
        lastInstantBase = null
        lastHitId = -1
        hitsInARow = 0
        placedAfterInstant = false
        obsidianOnTarget = false
        hitIds.clear()
        deadIds.clear()
    }

    fun startTick() {
        hitBase = null
        placedAfterInstant = false
        while (hitIds.size > 100) hitIds.remove(hitIds.first())
    }
}
