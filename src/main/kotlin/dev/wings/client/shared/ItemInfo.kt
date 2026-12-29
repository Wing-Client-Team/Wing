package dev.wings.client.shared

import net.minecraft.core.component.DataComponents
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantment
import kotlin.math.ceil

// Things several modules want to know about an item.
object ItemInfo {
    private val ARMOR = setOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

    // How much is left in percent, rounded up. Things that can't break have 100.
    fun durability(stack: ItemStack): Int {
        if (!stack.isDamageableItem) return 100
        return 100 - (stack.damageValue * 100.0 / stack.maxDamage).toInt()
    }

    // Same, but rounded down and at least 1.
    fun durabilityRoundedDown(stack: ItemStack): Int {
        if (!stack.isDamageableItem) return 100
        return (100 - ceil(stack.damageValue * 100.0 / stack.maxDamage).toInt()).coerceIn(1, 100)
    }

    // 0 without the enchantment.
    fun enchantment(stack: ItemStack, enchantment: ResourceKey<Enchantment>): Int {
        return stack.enchantments.entrySet().firstOrNull { it.key.`is`(enchantment) }?.intValue ?: 0
    }

    // Broken ones count too.
    fun isElytra(stack: ItemStack): Boolean = stack.has(DataComponents.GLIDER)

    // Where a player can wear this, or null if they can't.
    fun armorSlot(entity: LivingEntity, stack: ItemStack): EquipmentSlot? {
        val slot = stack.get(DataComponents.EQUIPPABLE)?.slot() ?: return null
        return slot.takeIf { it in ARMOR && entity.isEquippableInSlot(stack, it) }
    }
}
