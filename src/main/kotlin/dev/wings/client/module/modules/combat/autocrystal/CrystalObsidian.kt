package dev.wings.client.module.modules.combat

import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.ServerState
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3

// Places obsidian for crystals to stand on.
object CrystalObsidian {
    private const val DELAY = 500.0

    // Whether we need another block, or the last one is still good.
    fun isNeeded(level: ClientLevel, self: LocalPlayer, entities: List<Entity>): Boolean {
        val last = CrystalState.lastObsidian
        val target = CrystalState.target
        if (last != null && target != null) {
            if (!CrystalBlocks.isEmpty(level, self, last, entities) || !CrystalBlocks.isInReach(level, self, last)) return true
            val damage = CrystalDamage.at(CrystalBlocks.crystalOn(last), target, CrystalPrediction.box(target))
            if (damage >= CrystalRules.minDamage(self, target, CrystalUse.PLACE)) return false
        }
        return CrystalState.baseTimer.passed(ServerState.scaled(DELAY))
    }

    fun canPlace(level: ClientLevel, pos: BlockPos, entities: List<Entity>): Boolean {
        return BlockPlacing.canPlace(level, pos, entities, CrystalPlace.air.value)
    }

    fun place(level: ClientLevel, self: LocalPlayer, pos: BlockPos) {
        // Without a crystal to put on it, the block would be a waste.
        val hasCrystal = self.offhandItem.`is`(Items.END_CRYSTAL) || CrystalSwap.has(self, Items.END_CRYSTAL)
        val entities = BlockPlacing.entitiesNear(level, self)
        if (!hasCrystal || !isNeeded(level, self, entities) || !canPlace(level, pos, entities)) return

        val hasSupport = BlockPlacing.findSupport(level, pos) != null
        val hit = BlockPlacing.clickFor(level, self, pos)
        val placed = CrystalSwap.withSilently(self, Items.OBSIDIAN) { BlockPlacing.click(self, hit) }
        if (!placed) return
        CrystalState.baseTimer.restart()
        CrystalState.lastObsidian = pos
        if (CrystalRotate.enabled && CrystalRotate.place.value) {
            CrystalRotation.lookAt(if (hasSupport) hit.location else Vec3.atCenterOf(pos))
        }
    }
}
