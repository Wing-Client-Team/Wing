package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.BlockItem

// Counts the blocks that all modules and the player place. Some servers ignore them if there are too many at once.
object PlaceLimit {
    private const val LONGEST_TIME = 2000.0
    private const val NANOS = 1_000_000.0

    private val sent = ArrayDeque<Long>()

    // The slot the server knows about.
    private var slot = -1

    // Chosen already, but not sent before the next movement packet.
    private var planned = 0

    init {
        Shared.onAfterSend { planned = 0 }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            sent.clear()
            slot = -1
            planned = 0
        }
    }

    // How many were placed in the last few milliseconds.
    fun count(milliseconds: Double): Int {
        val now = System.nanoTime()
        return sent.count { (now - it) / NANOS < milliseconds } + planned
    }

    fun plan(blocks: Int) {
        planned += blocks
    }

    // Called by the mixin for everything that is really sent.
    fun onSent(packet: Packet<*>) {
        if (packet is ServerboundSetCarriedItemPacket) slot = packet.slot
        if (packet !is ServerboundUseItemOnPacket) return
        val self = Minecraft.getInstance().player ?: return
        val item = when {
            packet.hand() == InteractionHand.OFF_HAND -> self.offhandItem
            slot == -1 -> self.mainHandItem
            else -> self.inventory.getItem(slot)
        }
        if (item.item !is BlockItem) return
        val now = System.nanoTime()
        sent.addLast(now)
        while ((now - sent.first()) / NANOS > LONGEST_TIME) sent.removeFirst()
    }
}
