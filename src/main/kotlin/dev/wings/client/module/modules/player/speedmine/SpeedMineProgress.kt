package dev.wings.client.module.modules.player

import dev.wings.client.shared.ServerState
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ShulkerBoxBlock

// Counts how much of each block the server thinks we have mined.
object SpeedMineProgress {
    private const val MAX_HISTORY = 200

    // Obsidian that was placed again waits a tick, so crystals can go first.
    private const val ALMOST_MINED = 0.99f

    // Runs at the end of every tick.
    fun tick(level: ClientLevel, self: LocalPlayer) {
        val lag = if (SpeedMine.tpsSync.value) ServerState.speed.toFloat() else 1f
        SpeedMineState.forgetFarShulkers(self)
        SpeedMineState.second?.let { countSecond(level, self, it, lag) }
        if (SpeedMineState.selected?.let { isOwnShulker(level, it) } == true) SpeedMineState.selected = null
        if (!SpeedMineState.isCounting) return

        val target = SpeedMineState.target
        if (target == null) {
            mineAgain(level, self)
            return
        }
        target.lastProgress = target.progress
        countTarget(level, self, target, lag)
        target.age += lag
    }

    fun isOwnShulker(level: ClientLevel, pos: BlockPos): Boolean {
        return pos in SpeedMineState.ownShulkers && level.getBlockState(pos).block is ShulkerBoxBlock
    }

    private fun countSecond(level: ClientLevel, self: LocalPlayer, second: MinedBlock, lag: Float) {
        val state = level.getBlockState(second.pos)
        if (state.isAir) {
            SpeedMineState.second = null
            return
        }
        val slot = SpeedMineTools.fastestSlot(self, state)
        second.lastProgress = second.progress
        second.progress += SpeedMineTools.progressPerTick(level, self, second.pos, slot, willHold = true) * lag
    }

    private fun mineAgain(level: ClientLevel, self: LocalPlayer) {
        val selected = SpeedMineState.selected ?: return
        if (MineRebreakGroup.mode.value != MineRebreak.FAST || self.isCreative) return
        if (SpeedMineTools.canBreak(level, self, selected)) SpeedMineState.target = MinedBlock(selected)
    }

    private fun countTarget(level: ClientLevel, self: LocalPlayer, target: MinedBlock, lag: Float) {
        val state = level.getBlockState(target.pos)
        if (MineRebreakGroup.isInstant && state.isAir) SpeedMineState.instantTimer.restart()
        if (!SpeedMineTools.canBreak(level, self, target.pos)) {
            whileGone(level, self)
            return
        }

        // Not while the block is gone, so we still know the right tool in the tick it is placed again.
        val slot = SpeedMineTools.fastestSlot(self, state)
        SpeedMineState.toolSlot = slot
        target.isMinedWithoutEfficiency = SpeedMineTools.isMinedWithoutEfficiency(level, self, target, slot)
        SpeedMineState.perTick = SpeedMineTools.progressPerTick(level, self, target.pos, slot) * lag
        val history = SpeedMineState.groundHistory
        if (MineRebreakGroup.mode.value == MineRebreak.FAST && history.isNotEmpty()) {
            for (onGround in history) {
                target.progress += SpeedMineTools.progressPerTick(level, self, target.pos, slot, onGround) * lag
            }
            history.clear()
            target.lastProgress = target.progress
            if (state.`is`(Blocks.OBSIDIAN)) {
                target.progress = target.progress.coerceIn(0f, ALMOST_MINED)
                target.lastProgress = target.progress
                return
            }
        }
        target.progress += SpeedMineState.perTick
    }

    private fun whileGone(level: ClientLevel, self: LocalPlayer) {
        when (MineRebreakGroup.mode.value) {
            MineRebreak.NONE -> SpeedMineActions.reset(level, self)
            MineRebreak.INSTANT -> Unit
            MineRebreak.FAST -> {
                val history = SpeedMineState.groundHistory
                history.addLast(self.onGround())
                // Drop the oldest, as the latest ticks tell more about where we stand now.
                if (history.size > MAX_HISTORY) history.removeFirst()
            }
        }
    }
}
