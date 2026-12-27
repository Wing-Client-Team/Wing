package dev.wings.client.module.modules.combat

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.Items
import net.minecraft.world.phys.BlockHitResult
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
        return CrystalState.baseTimer.passed(CrystalConnection.scaled(DELAY))
    }

    fun canPlace(level: ClientLevel, pos: BlockPos, entities: List<Entity>): Boolean {
        return level.getBlockState(pos).canBeReplaced() && level.worldBorder.isWithinBounds(pos) &&
            entities.none { it.isAlive && it.blocksBuilding && it.boundingBox.intersects(pos) } &&
            (CrystalPlace.air.value || findSupport(level, pos) != null)
    }

    fun place(level: ClientLevel, self: LocalPlayer, pos: BlockPos) {
        // Without a crystal to put on it, the block would be a waste.
        val hasCrystal = self.offhandItem.`is`(Items.END_CRYSTAL) || CrystalSwap.has(self, Items.END_CRYSTAL)
        val entities = CrystalBlocks.entitiesNear(level, self)
        if (!hasCrystal || !isNeeded(level, self, entities) || !canPlace(level, pos, entities)) return

        val support = findSupport(level, pos)
        val hit = if (support != null) {
            BlockHitResult(faceCenter(pos, support), support.opposite, pos.relative(support), false)
        } else {
            val side = CrystalBlocks.facesTowards(level, self, pos).firstOrNull() ?: Direction.DOWN
            BlockHitResult(faceCenter(pos, side), side, pos, false)
        }
        val placed = CrystalSwap.withSilently(self, Items.OBSIDIAN) {
            val swing = self.mainHandItem.interactAnimation
            Minecraft.getInstance().gameMode?.useItemOn(self, InteractionHand.MAIN_HAND, hit)
            self.swing(InteractionHand.MAIN_HAND, swing, false)
        }
        if (!placed) return
        CrystalState.baseTimer.restart()
        CrystalState.lastObsidian = pos
        if (CrystalRotate.enabled && CrystalRotate.place.value) {
            CrystalRotation.lookAt(if (support != null) hit.location else Vec3.atCenterOf(pos))
        }
    }

    // A neighbor to click on. Skips blocks that would open a screen.
    private fun findSupport(level: ClientLevel, pos: BlockPos): Direction? {
        return SUPPORT_ORDER.firstOrNull { side ->
            val neighbor = pos.relative(side)
            val state = level.getBlockState(neighbor)
            !state.canBeReplaced() && state.getMenuProvider(level, neighbor) == null
        }
    }

    private fun faceCenter(pos: BlockPos, side: Direction): Vec3 = Vec3.atCenterOf(pos).add(side.unitVec3.scale(0.5))

    private val SUPPORT_ORDER =
        listOf(Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP)
}
