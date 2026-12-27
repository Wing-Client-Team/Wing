package dev.wings.client.module.modules.combat

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.component.DataComponents
import net.minecraft.network.HashedStack
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.Item

// Clicks items into the offhand.
object TotemInventory {
    // The offhand in the inventory screen, and the number key that stands for it.
    private const val OFFHAND_SLOT = 45
    private const val OFFHAND_BUTTON = 40

    // Where the last item came from, so two items keep trading the same place.
    private var lastSource = -1

    fun forget() {
        lastSource = -1
    }

    // Whether the item is in the offhand or can be moved there.
    fun has(self: LocalPlayer, item: Item?): Boolean {
        return item != null && (self.offhandItem.`is`(item) || findStored(self, item) != null)
    }

    // Main inventory first, then the hotbar from the right. The crafting grid can't be used without XCarry.
    private fun findStored(self: LocalPlayer, item: Item): Int? {
        return (Inventory.INVENTORY_SIZE - 1 downTo 0).firstOrNull { self.inventory.getItem(it).`is`(item) }
    }

    // Slot numbers differ between screens.
    private fun menuSlot(self: LocalPlayer, index: Int): Int? {
        val slots = self.containerMenu.slots
        return slots.indices.firstOrNull { slots[it].container === self.inventory && slots[it].containerSlot == index }
    }

    fun source(self: LocalPlayer, item: Item): Int? {
        val screen = Minecraft.getInstance().gui.screen()
        // An open chest or shulker box is used first.
        val opened = if (screen is ContainerScreen || screen is ShulkerBoxScreen) {
            self.containerMenu.slots.indices.firstOrNull { self.containerMenu.slots[it].item.`is`(item) }
        } else {
            null
        }
        val found = opened ?: menuSlot(self, findStored(self, item) ?: return null) ?: return null
        val reusable = screen !is AbstractContainerScreen<*> || screen is InventoryScreen
        if (lastSource != -1 && reusable && self.inventory.getItem(lastSource).`is`(item)) {
            return menuSlot(self, lastSource) ?: found
        }
        return found
    }

    // Returns true if we clicked.
    fun moveToOffhand(self: LocalPlayer, item: Item, tickFrame: Boolean): Boolean {
        val source = source(self, item) ?: return false
        val menu = self.containerMenu
        val stack = menu.slots[source].item
        val isFood = stack.has(DataComponents.FOOD)
        if (isFood && !tickFrame) return false

        val sprinting = self.isSprinting
        if (sprinting) send(self, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING)
        // Put down whatever is on the mouse.
        if (!menu.carried.isEmpty) {
            (Inventory.INVENTORY_SIZE - 1 downTo 0).firstOrNull { self.inventory.getItem(it).isEmpty }
                ?.let { menuSlot(self, it) }
                ?.let { click(self, it, 0, ContainerInput.PICKUP) }
        }
        val slot = menu.slots[source]
        lastSource = if (slot.container === self.inventory) slot.containerSlot else -1

        var clicked = true
        // Only the inventory screen has the offhand as a slot, so other screens always swap.
        if (menu !== self.inventoryMenu || (AutoTotem.modern.value && menu.carried.isEmpty)) {
            click(self, source, OFFHAND_BUTTON, ContainerInput.SWAP)
        } else if (menu.slots.size > OFFHAND_SLOT) {
            click(self, source, 0, ContainerInput.PICKUP)
            click(self, OFFHAND_SLOT, 0, ContainerInput.PICKUP)
            if (!menu.carried.isEmpty) click(self, source, 0, ContainerInput.PICKUP)
        } else {
            clicked = false
        }

        val minecraft = Minecraft.getInstance()
        if (clicked && minecraft.gui.screen() !is AbstractContainerScreen<*>) {
            self.connection.send(ServerboundContainerClosePacket(menu.containerId))
        }
        if (sprinting) send(self, ServerboundPlayerCommandPacket.Action.START_SPRINTING)
        // Carry on eating with the new food.
        if (clicked && isFood && minecraft.options.keyUse.isDown) {
            minecraft.gameMode?.useItem(self, InteractionHand.OFF_HAND)
        }
        return clicked
    }

    // The same swap and closing as moveToOffhand, as packets that can be sent from another thread.
    // Only right while a totem is in the offhand, as it claims what the slots hold once that one is gone.
    fun popClick(self: LocalPlayer, slot: Int): TotemInstant.Click {
        val menu = self.inventoryMenu
        val hashes = self.connection.decoratedHashOpsGenenerator()
        val changed = Int2ObjectOpenHashMap<HashedStack>()
        changed.put(slot, HashedStack.EMPTY)
        changed.put(OFFHAND_SLOT, HashedStack.create(menu.slots[slot].item, hashes))
        val swap = ServerboundContainerClickPacket(
            menu.containerId, menu.stateId, slot.toShort(), OFFHAND_BUTTON.toByte(), ContainerInput.SWAP,
            changed, HashedStack.EMPTY
        )
        val screen = Minecraft.getInstance().gui.screen()
        val close = if (screen !is AbstractContainerScreen<*>) ServerboundContainerClosePacket(menu.containerId) else null
        return TotemInstant.Click(self.id, self.connection.connection, listOfNotNull(swap, close), menu.containerId, slot)
    }

    // Catches our side up with a swap the network thread has sent.
    fun applySent(self: LocalPlayer, slot: Int) {
        val menu = self.containerMenu
        val source = menu.slots[slot]
        lastSource = if (source.container === self.inventory) source.containerSlot else -1
        menu.clicked(slot, OFFHAND_BUTTON, ContainerInput.SWAP, self)
    }

    private fun click(self: LocalPlayer, slot: Int, button: Int, input: ContainerInput) {
        val menu = self.containerMenu
        Minecraft.getInstance().gameMode?.handleContainerInput(menu.containerId, slot, button, input, self)
    }

    private fun send(self: LocalPlayer, action: ServerboundPlayerCommandPacket.Action) {
        self.connection.send(ServerboundPlayerCommandPacket(self, action))
    }
}
