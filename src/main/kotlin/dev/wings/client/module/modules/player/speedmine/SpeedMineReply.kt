package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.combat.CrystalConnection
import dev.wings.client.module.modules.combat.CrystalTimer
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.ceil

// Notices when the server didn't break a block we told it to break.
object SpeedMineReply {
    private const val MIN_WAIT = 750.0
    private const val PINGS = 15
    private const val TICK = 50.0

    private val timer = CrystalTimer()
    private var waiting: BlockPos? = null

    fun start(pos: BlockPos) {
        if (waiting != null) return
        waiting = pos
        timer.restart()
    }

    fun clear() {
        waiting = null
    }

    // Called by the mixin.
    fun onBlockUpdate(pos: BlockPos, state: BlockState) {
        if (!state.isAir) return
        if (pos == waiting) clear()
        // Whoever places a shulker box here next, it may not be ours.
        SpeedMineState.ownShulkers.remove(pos)
    }

    fun isOverdue(level: ClientLevel, self: LocalPlayer): Boolean {
        val pos = waiting ?: return false
        if (pos != SpeedMineState.target?.pos || !SpeedMineTools.canBreak(level, self, pos)) {
            clear()
            return false
        }
        if (!MineRebreakGroup.isInstant || MineSwapGroup.mode.value == MineSwap.NONE) return false
        return timer.passed(waitTime(self))
    }

    private fun waitTime(self: LocalPlayer): Double {
        val wait = maxOf(ceil(CrystalConnection.ping(self) * PINGS / TICK) * TICK, MIN_WAIT)
        val scaled = if (SpeedMine.tpsSync.value) CrystalConnection.scaled(wait) else wait
        // The setting is in seconds.
        return scaled + MineRebreakGroup.instantDelay.value * 1000.0
    }
}
