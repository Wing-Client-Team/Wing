package dev.wings.client.module.modules.combat

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet

// Keeps back our hits and placements until the server knows that we turned.
object CrystalPackets {
    private val held = mutableListOf<Packet<*>>()
    private var isHolding = false

    // Speed Mine acts first, so its packets may already be here when Auto Crystal starts.
    fun reset() {
        if (!CrystalRotation.isUrgent) held.clear()
    }

    // Everything the action sends is kept back.
    fun hold(action: () -> Unit) {
        isHolding = true
        try {
            action()
        } finally {
            isHolding = false
        }
    }

    // Called by the mixin. Returns true if the packet should not be sent yet.
    fun keep(packet: Packet<*>): Boolean {
        if (!isHolding || !Minecraft.getInstance().isSameThread) return false
        held += packet
        return true
    }

    fun release(self: LocalPlayer) {
        if (CrystalRotation.isUrgent) return
        val packets = held.toList()
        held.clear()
        packets.forEach { self.connection.send(it) }
    }
}
