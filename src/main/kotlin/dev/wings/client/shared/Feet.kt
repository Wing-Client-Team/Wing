package dev.wings.client.shared

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import kotlin.math.floor
import kotlin.math.roundToInt

// Where someone stands, in blocks.
object Feet {
    private const val TOLERANCE = 0.0625
    private const val TOUCHING = 1.0E-7
    private const val TICKS_PER_SECOND = 20.0
    private const val KMH = 3.6

    // The height is rounded, so standing on a slab counts as the block above it.
    fun cell(entity: Entity): BlockPos {
        return BlockPos(floor(entity.x).toInt(), entity.y.roundToInt(), floor(entity.z).toInt())
    }

    // All blocks the feet are in: 1, 2 or 4.
    fun cells(entity: Entity): Set<BlockPos> {
        val y = cell(entity).y
        val box = entity.boundingBox.deflate(TOLERANCE)
        return listOf(box.minX, box.maxX).flatMap { x ->
            listOf(box.minZ, box.maxZ).map { z -> BlockPos(floor(x).toInt(), y, floor(z).toInt()) }
        }.toSet()
    }

    // The blocks next to those, without the ones above and below.
    fun around(entity: Entity): Set<BlockPos> {
        val cells = cells(entity)
        return cells.flatMap { cell -> Direction.Plane.HORIZONTAL.map { cell.relative(it) } }.toSet() - cells
    }

    // Unlike AABB.intersects, two boxes that only touch because of rounding don't count.
    fun overlap(first: AABB, second: AABB): Boolean {
        if (!first.intersects(second)) return false
        val shared = first.intersect(second)
        return minOf(shared.xsize, shared.ysize, shared.zsize) > TOUCHING
    }

    // Whether the feet are in something like a trapdoor or a chest.
    fun isInPartialBlock(level: ClientLevel, entity: Entity): Boolean = cells(entity).any { pos ->
        val shape = level.getBlockState(pos).getCollisionShape(level, pos, CollisionContext.empty())
        !shape.isEmpty && shape.bounds().let { minOf(it.xsize, it.ysize, it.zsize) < 1.0 }
    }

    // Over the ground, in km/h. A sprinting player reaches about 20.
    fun speed(self: LocalPlayer): Double {
        return MovementPrediction.motion(self).horizontalDistance() * TICKS_PER_SECOND * KMH
    }
}
