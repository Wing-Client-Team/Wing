package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.movement.ElytraDurability
import dev.wings.client.module.modules.movement.ElytraFly
import dev.wings.client.shared.ItemInfo
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

// Shares the chest slot with Elytra Fly. Two modules changing it would keep undoing each other.
object ArmorElytra {
    // With this much left, Elytra Fly replaces it even if Min is lower.
    private const val LOWEST = 2

    // Elytra Fly needs the elytra we wear, or is about to replace it. We only step in when it can do neither.
    fun isTaken(self: LocalPlayer, worn: ItemStack): Boolean {
        if (!ElytraFly.enabled || !ItemInfo.isElytra(worn)) return false
        return !isWornOut(worn) || ElytraDurability.replace.value && worn.`is`(Items.ELYTRA) && hasFresh(self)
    }

    // Whether this elytra has so little left that Elytra Fly has no use for it.
    fun isWornOut(stack: ItemStack): Boolean {
        if (!ElytraFly.enabled || !ItemInfo.isElytra(stack) || !stack.isDamageableItem) return false
        return stack.maxDamage - stack.damageValue <= maxOf(ElytraDurability.min.value.toInt(), LOWEST)
    }

    private fun hasFresh(self: LocalPlayer): Boolean = (0 until Inventory.INVENTORY_SIZE).any {
        val stack = self.inventory.getItem(it)
        // Counts them like Elytra Fly does, which leaves out unbreakable ones.
        stack.`is`(Items.ELYTRA) && stack.isDamageableItem && !isWornOut(stack)
    }
}
