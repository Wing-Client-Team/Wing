package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.shared.ItemSwap
import dev.wings.client.shared.Timer
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.Item

// Gets items into the main hand and puts them back.
object CrystalSwap {
    private const val TICK = 50.0

    private val manualTimer = Timer()
    private val delayTimer = Timer()
    private var resting = false

    // Whether the player switched items too recently to place or hit.
    val isPenalized: Boolean
        get() = !manualTimer.passed(CrystalMisc.swapPenalty.value * TICK)

    fun reset() {
        manualTimer.clear()
        delayTimer.restart()
        ItemSwap.forget(this)
        resting = false
    }

    // Called whenever the player switches items.
    fun onSwitch() {
        manualTimer.restart()
        delayTimer.restart()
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
        if (CrystalMisc.autoSwap.value == CrystalSwapMode.NORMAL && CrystalMisc.swapBack.value) {
            ItemSwap.release(self, this)
        } else {
            ItemSwap.forget(this)
        }
    }

    private fun usesInventory(): Boolean {
        if (CrystalMining.needsInventorySwap()) return true
        return CrystalMisc.autoSwap.value == CrystalSwapMode.SILENT && CrystalMisc.silent.value != CrystalSilentMode.NORMAL
    }

    private fun find(self: LocalPlayer, item: Item, slots: Int): Int? {
        return ItemSwap.find(self, slots) { it.`is`(item) }
    }

    private fun switchForGood(self: LocalPlayer, item: Item): (() -> Unit)? {
        if (!delayTimer.passed(CrystalMisc.swapDelay.value * TICK)) return null
        val slot = find(self, item, Inventory.getSelectionSize()) ?: return null
        ItemSwap.hold(self, this, slot)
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
            ItemSwap.select(self, hotbar)
            return {
                ItemSwap.select(self, previous)
                resting = CrystalMisc.strictTiming.value
            }
        }

        val slot = find(self, item, Inventory.INVENTORY_SIZE) ?: return null
        val hand = if (mode == CrystalSilentMode.PICK) self.inventory.suitableHotbarSlot else previous
        if (!ItemSwap.exchange(self, slot, hand)) return null
        ItemSwap.select(self, hand)
        return {
            ItemSwap.exchange(self, slot, hand)
            ItemSwap.select(self, previous)
            resting = mode == CrystalSilentMode.ALTERNATIVE || CrystalMisc.strictTiming.value
        }
    }

    // Selecting another slot would reset the block Speed Mine works on. The next crystal has to wait for that block.
    private fun exchangeWhileMining(self: LocalPlayer, item: Item): (() -> Unit)? {
        val slot = find(self, item, Inventory.INVENTORY_SIZE) ?: return null
        val hand = self.inventory.selectedSlot
        if (!ItemSwap.exchange(self, slot, hand)) return null
        CrystalMining.waitForBlock = true
        return {
            ItemSwap.exchange(self, slot, hand)
            resting = true
        }
    }
}
