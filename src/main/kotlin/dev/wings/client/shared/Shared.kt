package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.player.LocalPlayer

// Runs the parts modules share, before and after all modules.
object Shared {
    fun initialize() {
        Friends.initialize()
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            ServerState.reset()
            ItemSwap.reset()
        }
    }

    // Called by the mixin every tick, after the player moved and before the server is told.
    fun startTick(self: LocalPlayer) {
        Rotations.startTick()
        PacketQueue.release(self)
        ServerState.startTick(self)
        ItemSwap.startTick(self)
    }

    // Called by the mixin around telling the server where we are and where we look.
    fun beforeSend(self: LocalPlayer) = Rotations.beforeSend(self)

    fun afterSend(self: LocalPlayer) {
        Rotations.afterSend(self)
        PacketQueue.release(self)
    }
}
