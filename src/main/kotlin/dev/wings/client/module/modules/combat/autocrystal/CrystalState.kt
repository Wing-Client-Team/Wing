package dev.wings.client.module.modules.combat

import dev.wings.client.shared.Players
import dev.wings.client.shared.Timer
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player

// Measures how long ago something happened, in milliseconds.
// What Auto Crystal remembers between ticks.
object CrystalState {
    val placeTimer = Timer()
    val hitTimer = Timer()
    val baseTimer = Timer()
    val awaitTimer = Timer()
    val stuckTimer = Timer()
    val shulkerTimer = Timer()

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
