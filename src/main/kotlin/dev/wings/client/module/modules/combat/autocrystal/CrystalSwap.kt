package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.mixin.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack

// Gets items into the main hand and puts them back.
object CrystalSwap {
    private const val TICK = 50.0

    private val manualTimer = CrystalTimer()
    private val delayTimer = CrystalTimer()
    private var lastSlot = -1
    private var returnSlot = -1
    private var resting = false

    // Whether the player switched items too recently to place or hit.
    val isPenalized: Boolean
        get() = !manualTimer.passed(CrystalMisc.swapPenalty.value * TICK)

    fun reset() {
        manualTimer.clear()
        delayTimer.restart()
        lastSlot = -1
        returnSlot = -1
        resting = false
    }

    // Our own switches update lastSlot, so any other change came from the player.
    fun tick(self: LocalPlayer) {
        val slot = self.inventory.selectedSlot
        if (lastSlot != -1 && slot != lastSlot) {
            manualTimer.restart()
            delayTimer.restart()
            returnSlot = -1
        }
        lastSlot = slot
    }

    // Some silent switches need a break. Returns true if this tick is one.
    fun rest(): Boolean = resting.also { resting = false }

    fun has(self: LocalPlayer, item: Item): Boolean {
        return find(self, item, if (usesInventory()) Inventory.INVENTORY_SIZE else Inventory.getSelectionSize()) != null
    }

    // Same as with, but always goes straight back, even if Auto Swap is off.
    fun withSilently(self: LocalPlayer, item: Item, action: () -> Unit): Boolean {
        if (self.mainHandItem.`is`(item)) {
            action()
            return true
        }
        val putBack = switchSilently(self, item) ?: return false
        val rested = resting
        action()
        putBack()
        resting = rested
        return true
    }

    // Runs the action with the item in the main hand. Returns false if that isn't possible.
    fun with(self: LocalPlayer, item: Item, action: () -> Unit): Boolean {
        if (self.mainHandItem.`is`(item)) {
            action()
            return true
        }
        val mode = CrystalMisc.autoSwap.value
        val putBack = when {
            mode == CrystalSwapMode.NONE -> null
            CrystalMining.needsInventorySwap() -> exchangeWhileMining(self, item)
            mode == CrystalSwapMode.NORMAL -> switchForGood(self, item)
            else -> switchSilently(self, item)
        } ?: return false
        action()
        putBack()
        return true
    }

    // Goes back to the item from before Normal switched.
    fun goBack(self: LocalPlayer) {
        if (returnSlot == -1) return
        if (CrystalMisc.autoSwap.value == CrystalSwapMode.NORMAL && CrystalMisc.swapBack.value) select(self, returnSlot)
        returnSlot = -1
    }

    fun findHotbar(self: LocalPlayer, matches: (ItemStack) -> Boolean): Int? {
        return (0 until Inventory.getSelectionSize()).firstOrNull { matches(self.inventory.getItem(it)) }
    }

    // Tells the server right away, as it may only look at our item once per tick.
    fun select(self: LocalPlayer, slot: Int) {
        self.inventory.selectedSlot = slot
        lastSlot = slot
        (Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor)?.`wing$ensureHasSentCarriedItem`()
    }

    // For other modules. Swap Delay and Swap Penalty treat it like a switch by the player.
    fun selectForOther(self: LocalPlayer, slot: Int) {
        if (slot != self.inventory.selectedSlot) noticeSwitch()
        select(self, slot)
    }

    // For switches that only the server is told about.
    fun noticeSwitch() {
        manualTimer.restart()
        delayTimer.restart()
    }

    private fun usesInventory(): Boolean {
        if (CrystalMining.needsInventorySwap()) return true
        return CrystalMisc.autoSwap.value == CrystalSwapMode.SILENT && CrystalMisc.silent.value != CrystalSilentMode.NORMAL
    }

    private fun find(self: LocalPlayer, item: Item, slots: Int): Int? {
        return (0 until slots).firstOrNull { self.inventory.getItem(it).`is`(item) }
    }

    private fun switchForGood(self: LocalPlayer, item: Item): (() -> Unit)? {
        if (!delayTimer.passed(CrystalMisc.swapDelay.value * TICK)) return null
        val slot = find(self, item, Inventory.getSelectionSize()) ?: return null
        if (returnSlot == -1) returnSlot = CrystalBreaker.chosenSlot(self)
        select(self, slot)
        return {}
    }

    private fun switchSilently(self: LocalPlayer, item: Item): (() -> Unit)? {
        val previous = self.inventory.selectedSlot
        val silent = CrystalMisc.autoSwap.value == CrystalSwapMode.SILENT
        val mode = if (silent) CrystalMisc.silent.value else CrystalSilentMode.NORMAL
        val hotbar = find(self, item, Inventory.getSelectionSize())
        if (mode == CrystalSilentMode.NORMAL || (mode == CrystalSilentMode.PICK && hotbar != null)) {
            if (hotbar == null) return null
            if (silent && mode == CrystalSilentMode.NORMAL) SpeedMine.onCrystalSwitch()
            select(self, hotbar)
            return {
                select(self, previous)
                resting = CrystalMisc.strictTiming.value
            }
        }

        val slot = find(self, item, Inventory.INVENTORY_SIZE) ?: return null
        val hand = if (mode == CrystalSilentMode.PICK) self.inventory.suitableHotbarSlot else previous
        if (!exchange(self, slot, hand)) return null
        select(self, hand)
        return {
            exchange(self, slot, hand)
            select(self, previous)
            resting = mode == CrystalSilentMode.ALTERNATIVE || CrystalMisc.strictTiming.value
        }
    }

    // Selecting another slot would reset the block Speed Mine works on. The next crystal has to wait for that block.
    private fun exchangeWhileMining(self: LocalPlayer, item: Item): (() -> Unit)? {
        val slot = find(self, item, Inventory.INVENTORY_SIZE) ?: return null
        val hand = self.inventory.selectedSlot
        if (!exchange(self, slot, hand)) return null
        CrystalMining.waitForBlock = true
        return {
            exchange(self, slot, hand)
            resting = true
        }
    }

    // Same as pressing a number key over a slot of the inventory.
    fun exchange(self: LocalPlayer, slot: Int, hotbar: Int): Boolean {
        val menu = self.inventoryMenu
        if (self.containerMenu !== menu || !menu.carried.isEmpty) return false
        val menuSlot = if (slot < Inventory.getSelectionSize()) slot + 36 else slot
        Minecraft.getInstance().gameMode?.handleContainerInput(
            menu.containerId, menuSlot, hotbar, ContainerInput.SWAP, self
        )
        return true
    }
}
