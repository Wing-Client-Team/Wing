package dev.wings.client.shared

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.phys.Vec3

// Keeps back hits, placements and so on until the server knows that we turned.
object PacketQueue {
    private class Turned(val point: Vec3, val packets: MutableList<Packet<*>> = mutableListOf())

    private val held = mutableListOf<Packet<*>>()

    // Things that need a rotation of their own, which go out after everything else.
    private val turned = mutableListOf<Turned>()
    private var target = held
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

    // Same, but the server is turned towards that point right before. This works for any number of points in one tick,
    // and leaves the rotation of the movement packet to other modules.
    fun hold(point: Vec3, action: () -> Unit) {
        val group = Turned(point).also { turned += it }
        target = group.packets
        try {
            hold(action)
        } finally {
            target = held
        }
    }

    // After the movement packet.
    internal fun releaseAll(self: LocalPlayer) {
        release(self)
        val groups = turned.toList()
        turned.clear()
        for (group in groups.filter { it.packets.isNotEmpty() }) {
            Rotations.sendNow(self, group.point)
            group.packets.forEach { self.connection.send(it) }
        }
        // Another module may have switched for good after this was held.
        val lastSlot = groups.flatMap { it.packets }.filterIsInstance<ServerboundSetCarriedItemPacket>().lastOrNull()?.slot
        val slot = self.inventory.selectedSlot
        if (lastSlot != null && lastSlot != slot) self.connection.send(ServerboundSetCarriedItemPacket(slot))
    }

    internal fun reset() {
        held.clear()
        turned.clear()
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
        target += packet
        return true
    }
}
