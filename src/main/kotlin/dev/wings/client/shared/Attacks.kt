package dev.wings.client.shared

import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundAttackPacket

// What was attacked this tick, by any module or the player. Hits between two ticks count for the next one.
object Attacks {
    private val ids = HashSet<Int>()

    val hasAttacked: Boolean
        get() = ids.isNotEmpty()

    fun hasHit(entityId: Int): Boolean = entityId in ids

    internal fun reset() = ids.clear()

    // Called by the mixin, also for attacks that are held.
    fun onSend(packet: Packet<*>) {
        if (packet is ServerboundAttackPacket) ids += packet.entityId()
    }
}
