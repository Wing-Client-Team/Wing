package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.player.SpeedMineState.clickTimer
import dev.wings.client.module.modules.player.SpeedMineState.startTimer
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action
import net.minecraft.world.phys.Vec3

// Starts mining a block when the player clicks it.
object SpeedMineClick {
    // While the button is held there is a click every tick, which should count as one.
    private const val HELD = 100.0
    private const val CLICK_RESET_DELAY = 100.0

    // Returns false if the game should handle the click itself. Forced clicks come from Speed Mine.
    fun click(level: ClientLevel, self: LocalPlayer, pos: BlockPos, forced: Boolean = false): Boolean {
        if (!SpeedMine.accepts(level.getBlockState(pos).block)) {
            SpeedMineState.queue.clear()
            SpeedMineActions.forget(level, self)
            return false
        }
        val gameType = Minecraft.getInstance().gameMode?.playerMode ?: return false
        if (self.isSpectator || self.isCreative || self.blockActionRestricted(level, pos, gameType)) return false

        val target = SpeedMineState.target
        if (!forced) {
            if (!clickTimer.passed(HELD)) {
                if (pos == target?.pos || pos in SpeedMineState.queue) clickTimer.restart()
                return true
            }
            if (!SpeedMineTools.canBreak(level, self, pos)) return true
        }
        if (SpeedMine.extraBreak.value && pos == SpeedMineState.second?.pos) return true
        if (self.eyePosition.distanceTo(Vec3.atCenterOf(pos)) > SpeedMine.range.value) return true

        clickTimer.restart()
        if (!forced && SpeedMineQueue.click(level, self, pos)) return true
        if (target != null) {
            if (pos == target.pos) {
                if (MineRebreakGroup.clickReset.value && startTimer.passed(CLICK_RESET_DELAY)) {
                    SpeedMineActions.forget(level, self)
                }
                return true
            }
            SpeedMineActions.reset(level, self)
        }
        if (SpeedMine.losesProgressOnSwitch && SpeedMineState.crystalSwitched) {
            SpeedMineState.crystalSwitched = false
            SpeedMineActions.reset(level, self)
            return true
        }
        start(level, self, pos.immutable())
        return true
    }

    private fun start(level: ClientLevel, self: LocalPlayer, pos: BlockPos) {
        val mined = MinedBlock(pos)
        SpeedMineState.selected = pos
        SpeedMineState.target = mined
        val face = SpeedMineActions.face(level, self, pos)
        if (SpeedMine.swing.value) SpeedMineActions.swing(self)

        val fastest = SpeedMineTools.fastestSlot(self, level.getBlockState(pos))
        val held = self.inventory.selectedSlot
        val swap = MineSwapGroup.mode.value
        // Early waits a tick instead, if it takes Efficiency to break the block at once.
        val isTooEarly = MineSwapGroup.isEarly && fastest != held &&
            !SpeedMineTools.isMinedWithoutEfficiency(level, self, MinedBlock(pos).apply { age = 1f }, fastest)
        val breaksAtOnce = (swap != MineSwap.NONE || fastest == held) && !isTooEarly &&
            SpeedMineTools.progressPerTick(level, self, pos, fastest) > SpeedMine.damage.value.toFloat()
        if (swap == MineSwap.NORMAL && fastest != held && MineSwapGroup.swapBack.value) SpeedMineState.returnSlot = held
        val putBack = if (breaksAtOnce || swap == MineSwap.NORMAL) SpeedMineActions.hold(self, fastest) else null
        val isInstant = breaksAtOnce && putBack != null

        SpeedMineActions.send(level, Action.START_DESTROY_BLOCK, pos, face)
        if (SpeedMine.extraBreak.value || isInstant) {
            // The game undoes this by itself if the server disagrees.
            SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, pos, face) {
                if (isInstant) Minecraft.getInstance().gameMode?.destroyBlock(pos)
            }
        }
        if (SpeedMine.extraBreak.value && SpeedMineState.second == null) SpeedMineState.second = MinedBlock(pos)
        if (isInstant) {
            if (swap == MineSwap.SILENT) { val _ = putBack() }
            clickTimer.clear()
        }
        SpeedMineActions.swing(self)
        startTimer.restart()
    }
}
