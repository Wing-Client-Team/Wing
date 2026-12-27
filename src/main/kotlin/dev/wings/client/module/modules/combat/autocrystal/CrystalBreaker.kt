package dev.wings.client.module.modules.combat

import dev.wings.mixin.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.protocol.game.ServerboundAttackPacket
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.tags.ItemTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object CrystalBreaker {
    private const val STUCK_TIME = 500.0
    private const val STUCK_HITS = 5
    private const val SWORD_TIME = 250.0

    private val swordTimer = CrystalTimer()
    private var swordSlot = -1
    private var slotBeforeSword = -1
    private var swordTick = 0

    // The last entity to appear, unless it was a crystal.
    private var lastOtherId = -1

    // Whether an instant hit already used up the hit of this tick.
    private var hasHit = false

    // Whether we turned to a crystal this tick.
    var hasRotated = false
        private set

    fun startTick(self: LocalPlayer) {
        hasRotated = false
        if (swordTimer.passed(SWORD_TIME)) putSwordAway(self)
    }

    // Normal hits, once per tick.
    fun tick(level: ClientLevel, self: LocalPlayer) {
        if (hasHit) {
            hasHit = false
            return
        }
        val target = CrystalState.target ?: return
        if (!CrystalBreak.enabled || CrystalSwap.isPenalized || CrystalConnection.isInvincible(self, target)) return
        if (!CrystalState.hitTimer.passed(CrystalBreak.delay.value)) return

        // After an instant hit, the server needs a moment to tell us that the crystal is gone.
        val waits = CrystalBreak.await.value && CrystalBreak.instant.value != CrystalInstant.NONE &&
            CrystalMining.almostMined() == null
        if (waits && !CrystalState.awaitTimer.passed(CrystalConnection.ping(self).toDouble())) return

        hit(level, self, findCrystal(level, self) ?: return)
    }

    // Hits a crystal the moment the server tells us about it.
    fun onSpawn(level: ClientLevel, self: LocalPlayer, entity: Entity) {
        if (entity !is EndCrystal) {
            lastOtherId = entity.id
            return
        }
        lastOtherId = -1
        val target = CrystalState.target ?: return
        if (!CrystalBreak.enabled || CrystalBreak.instant.value == CrystalInstant.NONE) return
        if (CrystalSwap.isPenalized || CrystalConnection.isInvincible(self, target)) return
        if (CrystalBreak.await.value && CrystalMining.almostMined() != null) return
        if (!isInReach(self, entity.position(), CrystalBlocks.canSee(level, self, entity.position()))) return

        val damage = CrystalDamage.at(entity.position(), target, target.boundingBox)
        val selfDamage = CrystalDamage.at(entity.position(), self, self.boundingBox)
        if (!CrystalRules.isBalanced(target, selfDamage, damage)) return
        if (damage < CrystalRules.minDamage(self, target, CrystalUse.HIT)) return
        if (CrystalRules.isDangerous(self, target, selfDamage, damage, CrystalUse.HIT)) return

        val base = baseOf(entity)
        if (CrystalBreak.instant.value == CrystalInstant.STRICT && CrystalState.lastInstantBase == base) return
        if (CrystalRotate.enabled && CrystalRotate.hit.value) CrystalRotation.lookAt(entity.position())
        attack(self, entity, visible = false)
        hasHit = true
        CrystalState.hitBase = base
        CrystalState.lastInstantBase = base
        CrystalState.lastHitId = entity.id
        CrystalState.hitsInARow = 0
        CrystalState.baseTimer.restart()

        val sequential = CrystalPlace.sequential.value
        if (sequential != CrystalSequential.NONE && !CrystalState.placedAfterInstant) {
            CrystalState.awaitTimer.restart()
            CrystalPlacer.place(level, self)
            CrystalState.placedAfterInstant = sequential == CrystalSequential.STRICT
        }
        hitFutureCrystals(level, self, entity.id)
    }

    private fun findCrystal(level: ClientLevel, self: LocalPlayer): EndCrystal? {
        val target = CrystalState.target ?: return null
        val minimum = CrystalRules.minDamage(self, target, CrystalUse.HIT)
        val targetBox = CrystalPrediction.box(target)
        val mined = CrystalMining.almostMined()
        val ownSpace = CrystalState.lastBase?.let { AABB(it.above()).expandTowards(0.0, 1.0, 0.0) }
        var best: EndCrystal? = null
        var bestDamage = 0f
        var own: EndCrystal? = null
        for (crystal in level.getEntitiesOfClass(EndCrystal::class.java, self.boundingBox.inflate(8.0))) {
            if (!canHit(self, crystal)) continue
            val damage = CrystalDamage.at(crystal.position(), target, targetBox, mined = mined)
            val selfDamage = CrystalDamage.at(crystal.position(), self, self.boundingBox)
            if (!CrystalRules.isBalanced(target, selfDamage, damage)) continue
            if (CrystalRules.isDangerous(self, target, selfDamage, damage, CrystalUse.HIT)) continue
            if (own == null && mined == null && ownSpace != null && crystal.boundingBox.intersects(ownSpace)) own = crystal
            if (damage >= minimum && damage > bestDamage) {
                best = crystal
                bestDamage = damage
            }
        }
        // With nothing better to hit, clear away the crystal we placed.
        return best ?: own
    }

    private fun canHit(self: LocalPlayer, crystal: EndCrystal): Boolean {
        val oldEnough = crystal.tickCount >= CrystalBreak.ticksExisted.value || CrystalMining.almostMined() != null
        return crystal.isAlive && oldEnough && isInReach(self, crystal.position(), self.hasLineOfSight(crystal))
    }

    private fun isInReach(self: LocalPlayer, crystal: Vec3, visible: Boolean): Boolean {
        val range = if (visible) CrystalBreak.range.value else CrystalBreak.wallRange.value
        return self.eyePosition.distanceTo(crystal) <= range
    }

    private fun hit(level: ClientLevel, self: LocalPlayer, crystal: EndCrystal) {
        // Notice when the same crystal survives several hits.
        val stuck = crystal.id == CrystalState.lastHitId && CrystalState.stuckTimer.passed(STUCK_TIME)
        CrystalState.hitsInARow = if (stuck) CrystalState.hitsInARow + 1 else 0
        CrystalState.lastHitId = crystal.id
        if (CrystalState.hitsInARow >= STUCK_HITS) CrystalState.stuckTimer.restart()
        if (CrystalBreak.resync.value && CrystalConnection.isLagging()) return

        attack(self, crystal, visible = true)
        hitFutureCrystals(level, self, crystal.id)
        CrystalState.hitBase = baseOf(crystal)
        if (CrystalRotate.enabled && CrystalRotate.hit.value) {
            CrystalRotation.lookAt(crystal.position().add(0.0, crystal.bbHeight / 4.0, 0.0))
            hasRotated = true
        }
        CrystalState.hitTimer.restart()
        CrystalState.baseTimer.restart()
    }

    private fun attack(self: LocalPlayer, crystal: EndCrystal, visible: Boolean) {
        swordTimer.restart()
        findSwordAgainstWeakness(self)?.let { sword ->
            slotBeforeSword = self.inventory.selectedSlot
            swordSlot = sword
            swordTick = self.tickCount
            CrystalSwap.select(self, sword)
        }

        (Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor)?.`wing$ensureHasSentCarriedItem`()
        self.connection.send(ServerboundAttackPacket(crystal.id))
        self.connection.send(ServerboundPunchPacket.INSTANCE)
        if (visible) {
            val hand = if (self.offhandItem.item === Items.END_CRYSTAL) {
                InteractionHand.OFF_HAND
            } else {
                InteractionHand.MAIN_HAND
            }
            self.swing(hand, self.getItemInHand(hand).attackAnimation, false)
        }
        CrystalState.hitIds += crystal.id
    }

    // The server only counts the damage of a new item from the next tick on, so keep the sword until we are done.
    fun putSwordAway(self: LocalPlayer) {
        if (swordSlot == -1) return
        val silent = CrystalBreak.weakness.value == CrystalWeakness.SILENT
        if (silent && self.inventory.selectedSlot == swordSlot) CrystalSwap.select(self, slotBeforeSword)
        swordSlot = -1
    }

    // Before crystals can take the place of the sword, it has to stay for a tick to have its effect.
    // Returns false if it still needs that. Silent swaps don't matter, as they give the sword right back.
    fun freeHand(self: LocalPlayer): Boolean {
        val inUse = swordSlot != -1 && self.inventory.selectedSlot == swordSlot
        if (!inUse || CrystalMisc.autoSwap.value == CrystalSwapMode.SILENT) return true
        if (self.tickCount == swordTick) return false
        if (CrystalMisc.autoSwap.value == CrystalSwapMode.NONE) putSwordAway(self)
        return true
    }

    // The slot the player had selected, even if there is a sword in the hand right now.
    fun chosenSlot(self: LocalPlayer): Int {
        val silent = CrystalBreak.weakness.value == CrystalWeakness.SILENT
        val selected = self.inventory.selectedSlot
        return if (silent && selected == swordSlot) slotBeforeSword else selected
    }

    // With Weakness a bare hand deals no damage, and then the crystal doesn't explode.
    private fun findSwordAgainstWeakness(self: LocalPlayer): Int? {
        if (CrystalBreak.weakness.value == CrystalWeakness.NONE || !self.hasEffect(MobEffects.WEAKNESS)) return null
        val held = self.mainHandItem
        if (held.has(DataComponents.TOOL) || held.`is`(ItemTags.SWORDS)) return null
        return CrystalSwap.findHotbar(self) { it.`is`(ItemTags.SWORDS) }
    }

    // Entities are numbered in order, so the next crystal probably gets one of the next numbers.
    private fun hitFutureCrystals(level: ClientLevel, self: LocalPlayer, id: Int) {
        for (next in id + 1 until id + CrystalBreak.factor.value.toInt()) {
            // The server kicks us for hitting things like items, so stop if the number is taken.
            if (next == lastOtherId || level.getEntity(next) != null) return
            self.connection.send(ServerboundAttackPacket(next))
            self.connection.send(ServerboundPunchPacket.INSTANCE)
            CrystalState.hitIds += next
        }
    }

    private fun baseOf(crystal: Entity): BlockPos = BlockPos.containing(crystal.position()).below()
}
