package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.combat.CrystalBlocks
import dev.wings.client.module.modules.combat.CrystalSwap
import dev.wings.mixin.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.world.InteractionHand

// The things Speed Mine tells the server.
object SpeedMineActions {
    fun face(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Direction {
        return CrystalBlocks.facesTowards(level, self, pos).firstOrNull() ?: Direction.UP
    }

    fun send(level: ClientLevel, action: Action, pos: BlockPos, face: Direction, before: () -> Unit = {}) {
        val gameMode = Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor ?: return
        gameMode.`wing$startPrediction`(level) { sequence ->
            before()
            ServerboundPlayerActionPacket(action, pos, face, sequence)
        }
    }

    fun swing(self: LocalPlayer) {
        self.swing(InteractionHand.MAIN_HAND, self.mainHandItem.attackAnimation, false)
        sendSwing(self)
    }

    // The player doesn't see this swing.
    fun sendSwing(self: LocalPlayer) = self.connection.send(ServerboundPunchPacket.INSTANCE)

    // Puts the item of that slot into our hand. Returns how to undo it, or null if that isn't possible.
    // Undoing returns false if it has to be tried again later.
    fun hold(self: LocalPlayer, slot: Int): (() -> Boolean)? {
        val hand = self.inventory.selectedSlot
        if (slot == hand) return { true }
        if (MineSwapGroup.usesInventory) {
            if (!CrystalSwap.exchange(self, slot, hand)) return null
            return { CrystalSwap.exchange(self, slot, hand) }
        }
        CrystalSwap.selectForOther(self, slot)
        return {
            CrystalSwap.selectForOther(self, hand)
            true
        }
    }

    // Stops mining and tells the server.
    fun reset(level: ClientLevel, self: LocalPlayer) {
        SpeedMineState.target?.let {
            send(level, Action.ABORT_DESTROY_BLOCK, it.pos, face(level, self, it.pos))
            sendSwing(self)
            val gameMode = Minecraft.getInstance().gameMode
            if (gameMode != null) {
                val accessor = gameMode as MultiPlayerGameModeAccessor
                accessor.`wing$setDestroying`(false)
                accessor.`wing$setDestroyProgress`(0f)
            }
        }
        SpeedMineState.clearTarget()
    }

    fun forget(level: ClientLevel, self: LocalPlayer) {
        SpeedMineState.selected = null
        reset(level, self)
    }
}
