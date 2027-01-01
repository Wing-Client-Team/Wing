package dev.wings.client.shared

import dev.wings.mixin.player.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.ItemStack

// Changes the item in the main hand, and remembers which one the player had.
object ItemSwap {
    private const val HOTBAR_MENU_START = 36

    private class Hold(val owner: Any, var slot: Int)

    // Modules that switched and want to go back later. The last one decides what is in the hand.
    private val holds = mutableListOf<Hold>()
    private var originalSlot = -1
    private var lastSlot = -1
    private val listeners = mutableListOf<() -> Unit>()

    // Called whenever the player switches, or a module does it in a way that should count the same.
    fun onSwitch(listener: () -> Unit) {
        listeners += listener
    }

    fun find(self: LocalPlayer, slots: Int = Inventory.INVENTORY_SIZE, matches: (ItemStack) -> Boolean): Int? {
        return (0 until slots).firstOrNull { matches(self.inventory.getItem(it)) }
    }

    fun findHotbar(self: LocalPlayer, matches: (ItemStack) -> Boolean): Int? {
        return find(self, Inventory.getSelectionSize(), matches)
    }

    // For a moment only: switch back with this too. Tells the server right away, as it may only look at our item once
    // per tick. It only counts the damage of a new item from the next tick on.
    fun select(self: LocalPlayer, slot: Int) {
        self.inventory.selectedSlot = slot
        lastSlot = slot
        (Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor)?.`wing$ensureHasSentCarriedItem`()
    }

    // Same, but it counts like a switch by the player.
    fun selectLikePlayer(self: LocalPlayer, slot: Int) {
        if (slot != self.inventory.selectedSlot) noticeSwitch()
        select(self, slot)
    }

    // Switches without going back.
    fun switchTo(self: LocalPlayer, slot: Int) {
        holds.lastOrNull()?.slot = slot
        select(self, slot)
    }

    // Switches until release is called. The player can end that at any time by switching.
    fun hold(self: LocalPlayer, owner: Any, slot: Int) {
        if (holds.isEmpty()) originalSlot = self.inventory.selectedSlot
        holds.removeIf { it.owner === owner }
        holds += Hold(owner, slot)
        select(self, slot)
    }

    // Goes back to the item of the module that switched before this one, or to the one of the player.
    fun release(self: LocalPlayer, owner: Any) {
        val hold = holds.find { it.owner === owner } ?: return
        val isInHand = hold === holds.last() && self.inventory.selectedSlot == hold.slot
        val original = originalSlot
        forget(owner)
        if (isInHand) select(self, holds.lastOrNull()?.slot ?: original)
    }

    // Stays on the current item instead.
    fun forget(owner: Any) {
        holds.removeIf { it.owner === owner }
        if (holds.isEmpty()) originalSlot = -1
    }

    // The slot the player had selected, even if a module holds something else right now.
    fun chosenSlot(self: LocalPlayer): Int = if (holds.isEmpty()) self.inventory.selectedSlot else originalSlot

    // Same as pressing a number key over a slot of the inventory. Returns false if that isn't possible right now.
    fun exchange(self: LocalPlayer, slot: Int, hotbar: Int): Boolean {
        val menu = self.inventoryMenu
        if (self.containerMenu !== menu || !menu.carried.isEmpty) return false
        val menuSlot = if (slot < Inventory.getSelectionSize()) slot + HOTBAR_MENU_START else slot
        Minecraft.getInstance().gameMode?.handleContainerInput(
            menu.containerId, menuSlot, hotbar, ContainerInput.SWAP, self
        )
        return true
    }

    // For switches that only the server is told about, if they should count like one by the player.
    fun noticeSwitch() = listeners.forEach { it() }

    internal fun reset() {
        holds.clear()
        originalSlot = -1
        lastSlot = -1
    }

    // Our own switches update lastSlot, so any other change came from the player.
    internal fun startTick(self: LocalPlayer) {
        val slot = self.inventory.selectedSlot
        if (lastSlot != -1 && slot != lastSlot) {
            holds.clear()
            originalSlot = -1
            noticeSwitch()
        }
        lastSlot = slot
    }
}
