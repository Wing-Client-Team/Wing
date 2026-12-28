package dev.wings.client.module.modules.combat

import dev.wings.client.shared.Attacks
import dev.wings.client.shared.ExplosionDamage
import dev.wings.client.shared.ItemSwap
import dev.wings.client.shared.PacketQueue
import dev.wings.client.shared.Players
import dev.wings.client.shared.Rotations
import dev.wings.client.shared.Timer
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.protocol.game.ServerboundAttackPacket
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.tags.ItemTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

// Hits crystals that are where a module wants to place blocks. Follows the Break settings of Auto Crystal.
class PlaceCrystals {
    companion object {
        private const val SWORD_TIME = 250.0
    }

    private val hitTimer = Timer()
    private val swordTimer = Timer()
    private var holdsSword = false

    // New: also those that the settings say are too young.
    fun find(level: ClientLevel, self: LocalPlayer, positions: List<BlockPos>, new: Boolean): EndCrystal? {
        if (!hitTimer.passed(CrystalBreak.delay.value)) return null
        return positions.firstNotNullOfOrNull { pos ->
            level.getEntitiesOfClass(EndCrystal::class.java, AABB(pos))
                .firstOrNull { (new || it.tickCount >= CrystalBreak.ticksExisted.value) && !isLethal(self, it) }
        }
    }

    // Breaking this crystal would pop our totem or kill us.
    fun isLethal(self: LocalPlayer, crystal: EndCrystal): Boolean {
        val damage = ExplosionDamage.at(crystal.position(), self, self.boundingBox, ExplosionDamage.CRYSTAL_POWER)
        return damage >= Players.health(self)
    }

    // With Weakness, a hit only counts with a sword that the server has seen for a tick.
    // Returns false if we took one out just now, so everything has to wait for the next tick.
    fun prepare(self: LocalPlayer): Boolean {
        if (CrystalBreak.weakness.value == CrystalWeakness.NONE || !self.hasEffect(MobEffects.WEAKNESS)) return true
        if (isStrong(self.mainHandItem)) {
            if (holdsSword) swordTimer.restart()
            return PlaceModules.slotLastTick == self.inventory.selectedSlot
        }
        val sword = ItemSwap.findHotbar(self) { it.`is`(ItemTags.SWORDS) } ?: return true
        // Goes through the queue, as another module may have switches in there.
        PacketQueue.hold {
            if (CrystalBreak.weakness.value == CrystalWeakness.SILENT) {
                ItemSwap.hold(self, this, sword)
                holdsSword = true
                swordTimer.restart()
            } else {
                ItemSwap.switchTo(self, sword)
            }
        }
        PacketQueue.release(self)
        return false
    }

    // The slot is that of the blocks. There is only one normal hit per tick for all modules.
    fun hit(self: LocalPlayer, crystal: EndCrystal, slot: Int?, rotate: Boolean) {
        if (isLethal(self, crystal)) return
        hitTimer.restart()
        if (Attacks.hasAttacked) return
        if (rotate) {
            PacketQueue.hold(closestPoint(self, crystal)) { attack(self, crystal, slot) }
        } else {
            PacketQueue.hold { attack(self, crystal, slot) }
            PacketQueue.release(self)
        }
    }

    // For the moment when a crystal appears, as well as between ticks.
    fun hitNow(self: LocalPlayer, crystal: EndCrystal, slot: Int?, rotate: Boolean) {
        if (isLethal(self, crystal)) return
        hitTimer.restart()
        if (Attacks.hasHit(crystal.id)) return
        if (rotate) Rotations.sendNow(self, closestPoint(self, crystal))
        attack(self, crystal, slot)
    }

    // Goes back to the item of the player.
    fun putSwordAway(self: LocalPlayer, now: Boolean = false) {
        if (!holdsSword || (!now && !swordTimer.passed(SWORD_TIME))) return
        holdsSword = false
        PacketQueue.hold { ItemSwap.release(self, this) }
        PacketQueue.release(self)
    }

    private fun attack(self: LocalPlayer, crystal: EndCrystal, slot: Int?) {
        val hand = self.inventory.selectedSlot
        // The server ignores normal hits with a spear.
        val hasSpear = self.mainHandItem.has(DataComponents.PIERCING_WEAPON)
        if (hasSpear && slot != null) ItemSwap.selectLikePlayer(self, slot)
        self.connection.send(ServerboundAttackPacket(crystal.id))
        self.connection.send(ServerboundPunchPacket.INSTANCE)
        val usesOffhand = self.offhandItem.`is`(Items.END_CRYSTAL)
        val swinging = if (usesOffhand) InteractionHand.OFF_HAND else InteractionHand.MAIN_HAND
        self.swing(swinging, self.getItemInHand(swinging).attackAnimation, false)
        self.resetAttackStrengthTicker()
        if (hasSpear) ItemSwap.selectLikePlayer(self, hand)
    }

    private fun isStrong(stack: ItemStack): Boolean = stack.has(DataComponents.TOOL) || stack.`is`(ItemTags.SWORDS)

    private fun closestPoint(self: LocalPlayer, crystal: EndCrystal): Vec3 {
        val eyes = self.eyePosition
        val box = crystal.boundingBox
        return Vec3(
            eyes.x.coerceIn(box.minX, box.maxX),
            eyes.y.coerceIn(box.minY, box.maxY),
            eyes.z.coerceIn(box.minZ, box.maxZ)
        )
    }
}
