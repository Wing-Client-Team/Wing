package dev.wings.client.shared

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.player.LocalPlayer

// Runs the parts modules share, before and after all modules.
object Shared {
    private val afterSend = mutableListOf<(LocalPlayer) -> Unit>()

    // Called every tick right after the server was told where we are, once held packets are sent too.
    fun onAfterSend(listener: (LocalPlayer) -> Unit) {
        afterSend += listener
    }

    fun initialize() {
        Friends.initialize()
        // Some modules only attack after everything in afterSend.
        ClientTickEvents.END_CLIENT_TICK.register { Attacks.reset() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            ServerState.reset()
            ItemSwap.reset()
            PacketQueue.reset()
            Attacks.reset()
            ServerMovement.reset()
            InventoryClicks.reset()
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
    fun beforeSend(self: LocalPlayer) {
        Rotations.beforeSend(self)
        ServerMovement.beforeSend(self)
    }

    fun afterSend(self: LocalPlayer) {
        Rotations.afterSend(self)
        PacketQueue.releaseAll(self)
        InventoryClicks.afterSend(self)
        ServerMovement.afterSend()
        afterSend.forEach { it(self) }
    }
}
