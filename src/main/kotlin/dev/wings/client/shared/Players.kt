package dev.wings.client.shared

import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

// Things several modules want to know about a target.
object Players {
    private val ARMOR = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

    fun health(entity: LivingEntity): Float = entity.health + entity.absorptionAmount

    fun armor(entity: LivingEntity): List<ItemStack> = ARMOR.map(entity::getItemBySlot)

    fun isNaked(entity: LivingEntity): Boolean = armor(entity).all { it.isEmpty }

    fun hasTotem(entity: LivingEntity): Boolean {
        return entity.mainHandItem.`is`(Items.TOTEM_OF_UNDYING) || entity.offhandItem.`is`(Items.TOTEM_OF_UNDYING)
    }

    // Same scoreboard team as us.
    fun isTeammate(self: Player, other: Player): Boolean {
        if (self === other) return false
        val team = self.team ?: return false
        val otherTeam = other.team ?: return false
        return team.isAlliedTo(otherTeam)
    }
}
