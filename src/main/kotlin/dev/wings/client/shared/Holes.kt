package dev.wings.client.shared

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.TorchBlock
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.floor
import kotlin.math.roundToInt

// Places surrounded by blocks that explosions can't break.
object Holes {
    private const val BLAST_RESISTANCE = 600f

    fun isInHole(level: ClientLevel, entity: Entity): Boolean {
        return isHole(level, BlockPos(floor(entity.x).toInt(), entity.y.roundToInt(), floor(entity.z).toInt()))
    }

    // One side may be open if the block there is safe too, which makes it a hole for two.
    fun isHole(level: ClientLevel, pos: BlockPos): Boolean {
        if (!hasRoom(level, pos)) return false
        val open = Direction.Plane.HORIZONTAL.filter { isFree(level.getBlockState(pos.relative(it))) }
        if (open.size > 1 || !hasWalls(level, pos, open)) return false
        val side = open.firstOrNull() ?: return true
        val other = pos.relative(side)
        return hasRoom(level, other) && hasWalls(level, other, listOf(side.opposite))
    }

    // Things that don't stop anyone from standing there.
    fun isFree(state: BlockState): Boolean {
        return state.isAir || state.`is`(BlockTags.FIRE) || state.`is`(BlockTags.BUTTONS) ||
            state.block is TorchBlock || state.`is`(Blocks.RAIL) || state.`is`(Blocks.LIGHT)
    }

    private fun hasRoom(level: ClientLevel, pos: BlockPos): Boolean {
        return isFree(level.getBlockState(pos)) && isFree(level.getBlockState(pos.above())) &&
            isWall(level, pos.below()) && !level.getBlockState(pos.below()).`is`(Blocks.END_PORTAL)
    }

    private fun hasWalls(level: ClientLevel, pos: BlockPos, open: List<Direction>): Boolean {
        return Direction.Plane.HORIZONTAL.all { it in open || isWall(level, pos.relative(it)) }
    }

    private fun isWall(level: ClientLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        return !isFree(state) && !state.`is`(Blocks.RESPAWN_ANCHOR) &&
            state.block.explosionResistance >= BLAST_RESISTANCE && state.getDestroySpeed(level, pos) != 0f
    }
}
