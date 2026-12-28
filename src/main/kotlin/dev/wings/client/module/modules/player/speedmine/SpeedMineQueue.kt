package dev.wings.client.module.modules.player

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3

// Remembers blocks the player clicks while another one is being mined.
object SpeedMineQueue {
    private val blocks
        get() = SpeedMineState.queue

    // Returns false if the block should be mined now.
    fun click(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Boolean {
        if (!SpeedMine.queue.value || pos == SpeedMineState.target?.pos) return false
        if (blocks.remove(pos)) return true
        if (blocks.isEmpty() && isFree(level, self)) return false
        blocks += pos.immutable()
        return true
    }

    // Runs every tick, after Speed Mine broke what it can.
    fun tick(level: ClientLevel, self: LocalPlayer) {
        if (!SpeedMine.queue.value) blocks.clear()
        blocks.removeIf {
            !SpeedMineTools.canBreak(level, self, it) || !SpeedMine.accepts(level.getBlockState(it).block) ||
                self.eyePosition.distanceTo(Vec3.atCenterOf(it)) > SpeedMine.range.value
        }
        val next = blocks.firstOrNull() ?: return
        if (!isFree(level, self) || !SpeedMineState.isCounting || SpeedMineBreaker.isFinishing) return
        // Then the click only resets that, so it takes another one.
        val isIgnored = SpeedMine.losesProgressOnSwitch && SpeedMineState.crystalSwitched
        SpeedMineClick.click(level, self, next, forced = true)
        if (!isIgnored) blocks.remove(next)
    }

    private fun isFree(level: ClientLevel, self: LocalPlayer): Boolean {
        val target = SpeedMineState.target ?: return true
        // Extra Break mines two blocks at once. At first, both are the same.
        if (SpeedMine.extraBreak.value && SpeedMineState.second?.pos == target.pos) return true
        // Instant would otherwise wait here for the next block.
        return target.wasBroken || !SpeedMineTools.canBreak(level, self, target.pos)
    }
}
