package dev.wings.client.module.modules.player

import dev.wings.client.shared.Timer
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3

// A block and how much of it is mined, from 0 to 1.
class MinedBlock(val pos: BlockPos) {
    var progress = 0f
    var lastProgress = 0f

    // How many ticks ago the server started counting.
    var age = 0f

    // Whether a tool with Efficiency isn't needed anymore. Remembered for when the block is gone.
    var isMinedWithoutEfficiency = false
}

// Everything Speed Mine remembers between ticks.
object SpeedMineState {
    private const val MAX_SHULKERS = 200
    private const val SHULKER_RANGE = 128.0

    val clickTimer = Timer()
    val startTimer = Timer()
    val instantTimer = Timer()
    val breakTimer = Timer()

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

    // We don't hear about changes to blocks that are far away.
    fun forgetFarShulkers(self: LocalPlayer) {
        ownShulkers.removeIf { self.eyePosition.distanceTo(Vec3.atCenterOf(it)) > SHULKER_RANGE }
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
