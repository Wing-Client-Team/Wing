package dev.wings.client.shared

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet

// Keeps back hits, placements and so on until the server knows that we turned.
object PacketQueue {
    private val held = mutableListOf<Packet<*>>()
    private var isHolding = false

    // Everything the action sends is kept back until the next movement packet.
    fun hold(action: () -> Unit) {
        isHolding = true
        try {
            action()
        } finally {
            isHolding = false
        }
    }

    // Sends what was held, unless the server still has to see a rotation first. Also happens after every movement packet.
    fun release(self: LocalPlayer) {
        if (Rotations.isTurning) return
        val packets = held.toList()
        held.clear()
        packets.forEach { self.connection.send(it) }
    }

    // Forgets what was held. Leaves it alone if another module is about to turn for it.
    fun clear() {
        if (!Rotations.isTurning) held.clear()
    }

    // Called by the mixin. Returns true if the packet should not be sent yet.
    fun keep(packet: Packet<*>): Boolean {
        if (!isHolding || !Minecraft.getInstance().isSameThread) return false
        held += packet
        return true
    }
}
