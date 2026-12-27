package dev.wings.client.module.modules.combat

import dev.wings.mixin.LocalPlayerAccessor
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.protocol.game.ServerboundAttackPacket
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.ItemTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Blocks

// Decides when to hit, and does it with the right item.
object AuraAttack {
    private const val CHARGE_OFFSET = 0.5
    private const val FULL_TICK_RATE = 20.0
    private const val WEAK_HEALTH = 1f
    private const val WEAK_MAX_HEALTH = 4f
    private const val LANDING_TICKS = 1
    private const val SMASH_FALL = 3.0

    // How Lag Back moves us, for the server and for ourselves.
    private const val LANDING_REACH = 1.1
    private const val SERVER_LIFT = 2.0
    private const val CLIENT_LIFT = 3.0

    private var returnSlot = -1

    // The sword we took out against Weakness, and the target we did that for.
    private var swordSlot = -1
    private var swordTarget: Entity? = null
    private var liftsBeforeLanding = false

    fun reset() {
        returnSlot = -1
        swordSlot = -1
        swordTarget = null
        liftsBeforeLanding = false
    }

    // Goes back to the item from before we switched for a target.
    fun swapBack(self: LocalPlayer) {
        // Leave the hand alone if the player put our sword away.
        val keepsSword = swordSlot == -1 || self.inventory.selectedSlot == swordSlot
        if (returnSlot != -1 && keepsSword) CrystalSwap.select(self, returnSlot)
        returnSlot = -1
        swordSlot = -1
        swordTarget = null
    }

    // Follows the Weakness setting of Auto Crystal. A new item only deals its damage from the next tick on,
    // so Silent keeps the sword until the target is gone. Only happens once per target, so the player can switch away.
    fun drawSwordAgainstWeakness(self: LocalPlayer, target: Entity) {
        val mode = CrystalBreak.weakness.value
        if (mode == CrystalWeakness.NONE || !self.hasEffect(MobEffects.WEAKNESS)) {
            swordTarget = null
            return
        }
        // Weapon already takes out something that works, unless that is Silent.
        if (target === swordTarget || (AuraWeapons.swaps && !AuraWeapons.isSilent)) return
        // Don't take crystals away from Auto Crystal. Without Auto Swap, it can only place what is in the hand.
        val holdsCrystals = self.mainHandItem.`is`(Items.END_CRYSTAL)
        if (AutoCrystal.enabled && (holdsCrystals || CrystalMisc.autoSwap.value == CrystalSwapMode.NONE)) return
        if (self.isUsingItem && self.usedItemHand == InteractionHand.MAIN_HAND) return

        // Auto Crystal may be holding its own sword right now, so look at what the player chose.
        if (isStrongAgainstWeakness(self.inventory.getItem(CrystalBreaker.chosenSlot(self)))) {
            swordTarget = target
            return
        }
        if (isStrongAgainstWeakness(self.mainHandItem)) return
        val sword = CrystalSwap.findHotbar(self) { it.`is`(ItemTags.SWORDS) } ?: return
        swordTarget = target
        swordSlot = sword
        if (mode == CrystalWeakness.SILENT && returnSlot == -1) returnSlot = self.inventory.selectedSlot
        CrystalSwap.select(self, sword)
    }

    private fun isStrongAgainstWeakness(stack: ItemStack): Boolean {
        return stack.has(DataComponents.TOOL) || stack.`is`(ItemTags.SWORDS)
    }

    fun isWeapon(self: LocalPlayer, stack: ItemStack): Boolean {
        return isSwordOrAxe(stack) || stack.`is`(Items.TRIDENT) || stack.`is`(Items.MACE) ||
            (stack.`is`(ItemTags.PICKAXES) && CrystalSwap.findHotbar(self, ::isSwordOrAxe) == null)
    }

    // From 0 to 1. With TPS Sync, the ticks the server is missing are taken off.
    fun charge(self: LocalPlayer): Float {
        val missing = if (Aura.tpsSync.value) FULL_TICK_RATE * (1.0 - 1.0 / CrystalConnection.scaled(1.0)) else 0.0
        return self.getAttackStrengthScale((CHARGE_OFFSET - missing).toFloat())
    }

    // Returns the hit, or null if this is not the time for it.
    fun prepare(self: LocalPlayer, target: Entity): (() -> Unit)? {
        if (!isCharged(self, target) || !AuraTargeting.isInRange(self, target)) return null
        if (shouldWaitForCrit(self, target)) return null

        val weapon = if (AuraWeapons.swaps) CrystalSwap.findHotbar(self, ::isSwordOrAxe) else null
        if (AuraWeapons.swaps && weapon != self.inventory.selectedSlot && isBusy(self)) return null

        val mace = findMace(self).takeIf { target !is LivingEntity || !AuraTargeting.isNaked(target) }
        // The server ignores normal hits with a spear.
        val used = self.inventory.getItem(mace ?: weapon ?: self.inventory.selectedSlot)
        if (used.has(DataComponents.PIERCING_WEAPON)) return null
        return { hit(self, target, weapon, mace) }
    }

    // Called by the mixin for the packet that tells the server where we are.
    fun adjustMovement(self: LocalPlayer, packet: ServerboundMovePlayerPacket): ServerboundMovePlayerPacket {
        if (!Aura.enabled || !liftsBeforeLanding || !packet.hasPosition()) return packet
        if (self.fallDistance <= SMASH_FALL) return packet
        val nextStep = self.boundingBox.expandTowards(0.0, self.deltaMovement.y * LANDING_REACH, 0.0)
        if (self.level().noCollision(self, nextStep)) return packet

        liftsBeforeLanding = false
        val x = packet.getX(self.x)
        val y = packet.getY(self.y) + SERVER_LIFT
        val z = packet.getZ(self.z)
        self.setPos(self.x, self.y + CLIENT_LIFT, self.z)
        return if (packet.hasRotation()) {
            ServerboundMovePlayerPacket.PosRot(
                x, y, z, packet.getYRot(0f), packet.getXRot(0f), packet.isOnGround, packet.horizontalCollision()
            )
        } else {
            ServerboundMovePlayerPacket.Pos(x, y, z, packet.isOnGround, packet.horizontalCollision())
        }
    }

    private fun isCharged(self: LocalPlayer, target: Entity): Boolean {
        // Mobs like chickens die from a weak hit too.
        val isEasyKill = target is LivingEntity && target !is Player &&
            AuraTargeting.health(target) <= WEAK_HEALTH && target.maxHealth <= WEAK_MAX_HEALTH
        return isEasyKill || charge(self) >= Aura.delay.value
    }

    // Hits deal more damage while falling, so wait when we go up or have just landed and might jump again.
    private fun shouldWaitForCrit(self: LocalPlayer, target: Entity): Boolean {
        val rising = !self.onGround() && self.fallDistance <= 0.0
        val landed = self.onGround() && Aura.groundTicks <= LANDING_TICKS
        return (rising || landed) && target is LivingEntity && canCrit(self)
    }

    private fun canCrit(self: LocalPlayer): Boolean {
        val feet = BlockPos.containing(self.x, self.boundingBox.minY, self.z)
        val inLiquid = self.isInWater || self.isInLava || self.level().getBlockState(feet).`is`(Blocks.WATER)
        return !inLiquid && !self.isPassenger && !self.abilities.flying && !self.isFallFlying && !self.onClimbable() &&
            !self.hasEffect(MobEffects.LEVITATION)
    }

    // Whether switching would stop us from eating. Silent may do that.
    private fun isBusy(self: LocalPlayer): Boolean {
        val mayInterrupt = AuraWeapons.isSilent && !AuraWeapons.pauseEating.value
        return !mayInterrupt && self.isUsingItem && self.usedItemHand == InteractionHand.MAIN_HAND
    }

    private fun findMace(self: LocalPlayer): Int? {
        val mode = AuraWeapons.mace.value
        if (AuraWeapons.isSilent || mode == AuraMace.NONE) return null
        val isFalling = self.fallDistance > SMASH_FALL
        val enchantment = when (mode) {
            AuraMace.DENSITY -> if (isFalling) Enchantments.DENSITY else return null
            AuraMace.SMART -> {
                if (isFalling || Aura.groundTicks <= LANDING_TICKS) Enchantments.DENSITY else Enchantments.BREACH
            }
            else -> Enchantments.BREACH
        }
        val best = CrystalSwap.findHotbar(self) { it.`is`(Items.MACE) && has(it, enchantment) }
        if (best != null || mode != AuraMace.SMART || !isFalling) return best
        return CrystalSwap.findHotbar(self) { it.`is`(Items.MACE) }
    }

    private fun hit(self: LocalPlayer, target: Entity, weapon: Int?, mace: Int?) {
        val previous = self.inventory.selectedSlot
        if (weapon != null && weapon != previous) {
            if (AuraWeapons.swap.value == AuraSwap.SWAP_BACK && returnSlot == -1) returnSlot = previous
            CrystalSwap.select(self, weapon)
        }
        // Sprinting hits are never critical.
        val sprints = self.isSprinting
        if (sprints) sendSprinting(self, false)
        if (mace != null) CrystalSwap.select(self, mace)

        self.connection.send(ServerboundAttackPacket(target.id))
        self.connection.send(ServerboundPunchPacket.INSTANCE)
        val usesOffhand = target is EndCrystal && self.offhandItem.`is`(Items.END_CRYSTAL)
        val hand = if (usesOffhand) InteractionHand.OFF_HAND else InteractionHand.MAIN_HAND
        self.swing(hand, self.getItemInHand(hand).attackAnimation, false)
        // Only our own hits count for this. Auto Crystal and mining make the server start over too, but if we waited
        // for that, we would never hit while they are busy.
        self.resetAttackStrengthTicker()
        // Only now, as the server forgets how far we fell when we move up.
        if (mace != null && AuraWeapons.lagBack.value) {
            liftsBeforeLanding = has(self.inventory.getItem(mace), Enchantments.DENSITY)
        }

        if (sprints) sendSprinting(self, true)
        if (AuraWeapons.isSilent) {
            CrystalSwap.select(self, previous)
        } else if (mace != null) {
            // The mace only has to be there for the hit. That way we keep the attack speed of the other item.
            CrystalSwap.select(self, weapon ?: previous)
        }
    }

    // Skips what the server already knows.
    private fun sendSprinting(self: LocalPlayer, sprinting: Boolean) {
        val known = self as LocalPlayerAccessor
        if (known.`wing$wasSprinting`() == sprinting) return
        val action = if (sprinting) {
            ServerboundPlayerCommandPacket.Action.START_SPRINTING
        } else {
            ServerboundPlayerCommandPacket.Action.STOP_SPRINTING
        }
        self.connection.send(ServerboundPlayerCommandPacket(self, action))
        known.`wing$setWasSprinting`(sprinting)
    }

    private fun isSwordOrAxe(stack: ItemStack): Boolean = stack.`is`(ItemTags.SWORDS) || stack.`is`(ItemTags.AXES)

    private fun has(stack: ItemStack, enchantment: ResourceKey<Enchantment>): Boolean {
        return stack.enchantments.keySet().any { it.`is`(enchantment) }
    }
}
