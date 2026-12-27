package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.combat.CrystalTimer
import net.minecraft.core.BlockPos

// A block and how much of it is mined, from 0 to 1.
class MinedBlock(val pos: BlockPos) {
    var progress = 0f
    var lastProgress = 0f
}

// Everything Speed Mine remembers between ticks.
object SpeedMineState {
    private const val MAX_SHULKERS = 200

    val clickTimer = CrystalTimer()
    val startTimer = CrystalTimer()
    val instantTimer = CrystalTimer()
    val breakTimer = CrystalTimer()

    // The block we count the progress of.
    var target: MinedBlock? = null

    // The block the player clicked. Fast goes back to it after breaking it.
    var selected: BlockPos? = null

    // With Extra Break, the server finishes this block on its own.
    var second: MinedBlock? = null

    var toolSlot = -1
    var returnSlot = -1
    var perTick = 0f

    // While the block is gone, whether we stood on the ground in each tick.
    val groundHistory = ArrayDeque<Boolean>()

    var isCounting = true
    var crystalSwitched = false

    val ownShulkers = LinkedHashSet<BlockPos>()

    fun addShulker(pos: BlockPos) {
        ownShulkers.add(pos)
        if (ownShulkers.size > MAX_SHULKERS) ownShulkers.remove(ownShulkers.first())
    }

    fun clearTarget() {
        target = null
        toolSlot = -1
        perTick = 0f
        groundHistory.clear()
        startTimer.restart()
        SpeedMineReply.clear()
    }

    fun clear() {
        clearTarget()
        clickTimer.clear()
        instantTimer.clear()
        breakTimer.clear()
        selected = null
        second = null
        returnSlot = -1
        isCounting = true
        crystalSwitched = false
    }
}
