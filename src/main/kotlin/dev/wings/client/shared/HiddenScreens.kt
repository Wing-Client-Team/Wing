package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket
import net.minecraft.world.inventory.AbstractContainerMenu

// Closes screens before they show up. While one was open for the server, it told us about changes of our inventory
// only as part of that screen, so we still have to read those.
object HiddenScreens {
    private var menu: AbstractContainerMenu? = null

    init {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> forget() }
    }

    fun close(self: LocalPlayer, packet: ClientboundOpenScreenPacket) {
        menu = packet.type.create(packet.containerId, self.inventory)
        self.connection.send(ServerboundContainerClosePacket(packet.containerId))
    }

    // Once another screen opens or we respawn. Closing it is too early, as the answer is still on its way.
    fun forget() {
        menu = null
    }

    // Called by the mixin.
    fun onContent(packet: ClientboundContainerSetContentPacket) {
        val menu = menu?.takeIf { it.containerId == packet.containerId() } ?: return
        menu.initializeContents(packet.stateId(), packet.items(), packet.carriedItem())
    }

    // Called by the mixin.
    fun onSlot(packet: ClientboundContainerSetSlotPacket) {
        val menu = menu?.takeIf { it.containerId == packet.containerId } ?: return
        menu.setItem(packet.slot, packet.stateId, packet.item)
    }
}
