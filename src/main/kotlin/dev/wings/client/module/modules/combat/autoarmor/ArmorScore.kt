package dev.wings.client.module.modules.combat

import dev.wings.client.shared.ItemInfo
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.component.DataComponents
import net.minecraft.tags.EnchantmentTags
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments

// What we want right now, besides the settings.
class ArmorNeeds(val bareHead: Boolean, val elytra: Boolean)

// Tells how good a piece of armor is.
object ArmorScore {
    // For things we shouldn't wear, and for an empty slot.
    const val UNUSABLE = -1.0

    private const val FAVORITE = 9999.0
    private const val PER_POINT = 10.0
    private const val WANTED_LEVEL = 3.0
    private const val OTHER_LEVEL = 0.1
    private const val ELYTRA_BREAKS = 1

    fun of(self: LocalPlayer, stack: ItemStack, slot: EquipmentSlot, needs: ArmorNeeds): Double {
        if (stack.isEmpty) return UNUSABLE
        if (ArmorSafe.enabled && ItemInfo.durability(stack) < ArmorSafe.amount.value) return UNUSABLE
        if (!ArmorPreferences.bindingCurse.value && isBound(stack)) return UNUSABLE
        if (ItemInfo.armorSlot(self, stack) != slot) return UNUSABLE
        if (slot == EquipmentSlot.CHEST && ArmorElytra.isWornOut(stack)) return UNUSABLE
        // Checked first, as servers can give an elytra armor points.
        if (slot == EquipmentSlot.CHEST && stack.`is`(Items.ELYTRA)) return elytra(stack, needs)
        if (slot == EquipmentSlot.HEAD && needs.bareHead) return UNUSABLE
        return armor(stack, slot)
    }

    fun isBound(stack: ItemStack): Boolean = ItemInfo.enchantment(stack, Enchantments.BINDING_CURSE) > 0

    private fun armor(stack: ItemStack, slot: EquipmentSlot): Double {
        val modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS) ?: return UNUSABLE
        val armor = modifiers.compute(Attributes.ARMOR, 0.0, slot)
        // Pumpkins and skulls.
        if (armor <= 0.0) return UNUSABLE
        val toughness = modifiers.compute(Attributes.ARMOR_TOUGHNESS, 0.0, slot).toInt()
        val favorite = ArmorPreferences.turtleShell.value && stack.`is`(Items.TURTLE_HELMET)
        return (if (favorite) FAVORITE else 0.0) + (armor + toughness) * PER_POINT + enchantments(stack, slot)
    }

    private fun enchantments(stack: ItemStack, slot: EquipmentSlot): Double {
        val blast = slot == EquipmentSlot.LEGS || ArmorPreferences.blast.value
        val wanted = if (blast) Enchantments.BLAST_PROTECTION else Enchantments.PROTECTION
        return stack.enchantments.entrySet().filterNot { it.key.`is`(EnchantmentTags.CURSE) }.sumOf {
            var perLevel = if (it.key.`is`(wanted)) WANTED_LEVEL else OTHER_LEVEL
            if (!ArmorPreferences.thorns.value && it.key.`is`(Enchantments.THORNS)) perLevel -= 1.0
            it.intValue * perLevel
        }
    }

    private fun elytra(stack: ItemStack, needs: ArmorNeeds): Double {
        if (!LivingEntity.canGlideUsing(stack, EquipmentSlot.CHEST)) return UNUSABLE
        if (ItemInfo.durabilityRoundedDown(stack) <= ELYTRA_BREAKS) return UNUSABLE
        val base = if (ArmorPreferences.elytra.value || needs.elytra) FAVORITE else 1.0
        return base + ItemInfo.enchantment(stack, Enchantments.UNBREAKING) +
            ItemInfo.enchantment(stack, Enchantments.MENDING)
    }
}
