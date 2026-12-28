package dev.wings.client.shared

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput

// Moves items between slots of our own inventory, all within one tick.
object InventoryClicks {
    // Slots of the inventory screen.
    const val HEAD = 5
    const val CHEST = 6
    const val LEGS = 7
    const val FEET = 8
    const val OFFHAND = 45

    private const val HOTBAR_START = 36
    private const val CLOSE_DELAY = 50.0
    private const val CONNECTION_LOST = 2500.0

    private val guards = mutableListOf<() -> Boolean>()
    private val clickTimer = Timer()

    // Whether the server still has to be told that we are done. Any closing does that, whoever sends it.
    @Volatile
    private var needsClose = false

    // For modules that send clicks from another thread. A guard returns false if we must not click right now.
    fun addGuard(guard: () -> Boolean) {
        guards += guard
    }

    fun canClick(self: LocalPlayer): Boolean {
        return self.isAlive && !self.isSpectator && self.containerMenu === self.inventoryMenu &&
            self.inventoryMenu.carried.isEmpty
    }

    // The slot in the inventory screen. The hotbar comes first in the inventory, then the rest, the armor and the offhand.
    fun menuSlot(index: Int): Int = when (index) {
        in 0 until Inventory.getSelectionSize() -> index + HOTBAR_START
        in Inventory.getSelectionSize() until Inventory.INVENTORY_SIZE -> index
        in Inventory.INVENTORY_SIZE until Inventory.SLOT_OFFHAND -> FEET - (index - Inventory.INVENTORY_SIZE)
        else -> OFFHAND
    }

    // Both are slots of the inventory screen. What was there goes back to where the item came from.
    // Returns false if nothing was clicked.
    fun move(self: LocalPlayer, from: Int, to: Int): Boolean {
        if (!isAllowed(self)) return false
        click(self, from, ContainerInput.PICKUP)
        click(self, to, ContainerInput.PICKUP)
        if (!self.inventoryMenu.carried.isEmpty) click(self, from, ContainerInput.PICKUP)
        return true
    }

    // Same as a click with shift. Make sure that there is room.
    fun quickMove(self: LocalPlayer, slot: Int): Boolean {
        if (!isAllowed(self)) return false
        click(self, slot, ContainerInput.QUICK_MOVE)
        return true
    }

    private fun isAllowed(self: LocalPlayer): Boolean = canClick(self) && guards.all { it() }

    private fun click(self: LocalPlayer, slot: Int, input: ContainerInput) {
        Minecraft.getInstance().gameMode?.handleContainerInput(self.inventoryMenu.containerId, slot, 0, input, self)
        clickTimer.restart()
        needsClose = true
    }

    // Called by the mixin for every packet, on any thread, before it is sent.
    fun onSend(packet: Packet<*>) {
        if (packet is ServerboundContainerClosePacket) needsClose = false
    }

    internal fun reset() {
        needsClose = false
    }

    // Closes the inventory for the server a moment later. That also puts away an item that got stuck on the mouse,
    // which would stop every other click.
    internal fun afterSend(self: LocalPlayer) {
        if (!needsClose || !clickTimer.passed(CLOSE_DELAY) || self.containerMenu !== self.inventoryMenu) return
        if (Minecraft.getInstance().gui.screen() is AbstractContainerScreen<*>) return
        if (ServerState.timeSinceLastPacket() > CONNECTION_LOST) return
        needsClose = false
        self.connection.send(ServerboundContainerClosePacket(self.inventoryMenu.containerId))
    }
}
