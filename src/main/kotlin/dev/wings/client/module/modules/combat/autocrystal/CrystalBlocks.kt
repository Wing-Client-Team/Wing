package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.MovementPrediction
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

// Questions about the blocks crystals stand on.
object CrystalBlocks {
    fun crystalOn(base: BlockPos): Vec3 = Vec3.atBottomCenterOf(base.above())

    fun isBase(level: ClientLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        if (!state.`is`(Blocks.OBSIDIAN) && !state.`is`(Blocks.BEDROCK)) return false
        // Speed Mine may have broken it already, even if we still see it.
        return !SpeedMine.mayBeGone(pos)
    }

    // Whether there is room for a crystal. Crystals we can hit don't count, as they will be gone.
    fun hasRoom(level: ClientLevel, self: LocalPlayer, base: BlockPos, entities: List<Entity>): Boolean {
        val space = freeSpace(level, base, if (CrystalPlace.lowerHitBox.value) 1.0 else 2.0) ?: return false
        val reach = CrystalBreak.range.value
        return entities.none { entity ->
            when {
                !entity.isAlive -> false
                entity is EndCrystal ->
                    entity.distanceToSqr(self.eyePosition) > reach * reach && entity.boundingBox.intersects(space)
                entity is Player && entity !== self -> isInTheWay(entity, space)
                else -> entity.boundingBox.intersects(space)
            }
        }
    }

    // Same, but crystals always count.
    fun isEmpty(level: ClientLevel, self: LocalPlayer, base: BlockPos, entities: List<Entity>): Boolean {
        if (!isBase(level, base)) return false
        val space = freeSpace(level, base, if (CrystalPlace.lowerHitBox.value) 0.9 else 2.0) ?: return false
        return entities.none {
            val fix = CrystalMisc.hitBoxFix.value && it is Player && it !== self
            it.isAlive && it.boundingBox.inflate(if (fix) 0.01 else 0.0).intersects(space)
        }
    }

    private fun freeSpace(level: ClientLevel, base: BlockPos, height: Double): AABB? {
        val above = level.getBlockState(base.above())
        val free = above.isAir || above.`is`(BlockTags.FIRE) || SpeedMine.hasJustBroken(base.above())
        if (!free) return null
        if (CrystalPlace.oldRules.value && !level.isEmptyBlock(base.above(2))) return null
        if (!level.worldBorder.isWithinBounds(base)) return null
        return AABB(base.above()).setMaxY(base.y + 1.0 + height)
    }

    private fun isInTheWay(player: Player, space: AABB): Boolean {
        val fix = CrystalMisc.hitBoxFix.value && !isAtWall(player) && !CrystalMining.isActive()
        val box = MovementPrediction.serverBox(player).let { if (fix) it.inflate(0.0001, 0.0, 0.0001) else it }
        if (box.intersects(space)) return true
        if (!CrystalExtrapolation.enabled) return false
        val ticks = CrystalExtrapolation.ticks.value.toInt()
        return CrystalPrediction.path(player).subList(1, ticks + 1).any {
            it.setMaxY(it.minY + player.bbHeight).intersects(space)
        }
    }

    // The game only keeps track of this for ourselves.
    private fun isAtWall(player: Player): Boolean {
        return !player.level().noBlockCollision(player, player.boundingBox.inflate(0.0001, 0.0, 0.0001))
    }

    // Whether one of the points chosen by Multipoint can be seen.
    fun canSeeBlock(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Boolean {
        val corner = Vec3.atLowerCornerOf(pos)
        val sides = listOf(0.05, 0.95)
        val points = when (CrystalMisc.multipoint.value) {
            CrystalMultipoint.FAST -> listOf(Vec3(0.5, 0.5, 0.5))
            CrystalMultipoint.X2 -> listOf(Vec3(0.5, 0.05, 0.5), Vec3(0.5, 1.0, 0.5))
            CrystalMultipoint.X4 -> {
                val height = if (self.eyeY > pos.y + 1.0) 0.95 else 0.05
                sides.flatMap { x -> sides.map { z -> Vec3(x, height, z) } }
            }
            CrystalMultipoint.X8 -> sides.flatMap { x -> sides.flatMap { y -> sides.map { z -> Vec3(x, y, z) } } }
        }
        return points.any { BlockPlacing.canSee(level, self, corner.add(it)) }
    }

    fun isInReach(level: ClientLevel, self: LocalPlayer, base: BlockPos): Boolean {
        val distance = self.eyePosition.distanceTo(Vec3.atCenterOf(base))
        if (distance > CrystalPlace.range.value) return false
        if (CrystalPlace.strictDirection.value && BlockPlacing.facesTowards(level, self, base).isEmpty()) return false
        return distance <= CrystalPlace.wallRange.value || CrystalPlace.smartTrace.value || canSeeBlock(level, self, base)
    }
}
