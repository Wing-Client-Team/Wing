package dev.wings.client.shared

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

// Everything about clicking on blocks to place new ones.
object BlockPlacing {
    private const val VIEW_DISTANCE = 128.0
    private const val NEARBY = 16.0
    private val SUPPORT_ORDER =
        listOf(Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP)

    // Everything that could be in the way of something near us.
    fun entitiesNear(level: ClientLevel, self: LocalPlayer): List<Entity> {
        return level.getEntities(null as Entity?, self.boundingBox.inflate(NEARBY)).toList()
    }

    // Without air, there has to be a neighbor to click on.
    fun canPlace(level: ClientLevel, pos: BlockPos, entities: List<Entity>, air: Boolean = false): Boolean {
        return level.getBlockState(pos).canBeReplaced() && level.worldBorder.isWithinBounds(pos) &&
            entities.none { it.isAlive && it.blocksBuilding && it.boundingBox.intersects(pos) } &&
            (air || findSupport(level, pos) != null)
    }

    // The side of a neighbor to click on. Skips neighbors that would open a screen.
    fun findSupport(level: ClientLevel, pos: BlockPos): Direction? {
        return SUPPORT_ORDER.firstOrNull { side ->
            val neighbor = pos.relative(side)
            val state = level.getBlockState(neighbor)
            !state.canBeReplaced() && state.getMenuProvider(level, neighbor) == null
        }
    }

    // The click that puts a block there. Without a neighbor, it clicks on the empty place itself.
    fun clickFor(level: ClientLevel, self: LocalPlayer, pos: BlockPos): BlockHitResult {
        val support = findSupport(level, pos)
        if (support != null) return BlockHitResult(faceCenter(pos, support), support.opposite, pos.relative(support), false)
        val side = facesTowards(level, self, pos).firstOrNull() ?: Direction.DOWN
        return BlockHitResult(faceCenter(pos, side), side, pos, false)
    }

    // Clicks with whatever is in the hand.
    fun click(self: LocalPlayer, hit: BlockHitResult, hand: InteractionHand = InteractionHand.MAIN_HAND) {
        val swing = self.getItemInHand(hand).interactAnimation
        Minecraft.getInstance().gameMode?.useItemOn(self, hand, hit)
        self.swing(hand, swing, false)
    }

    fun canSee(level: ClientLevel, self: LocalPlayer, point: Vec3): Boolean {
        if (self.eyePosition.distanceTo(point) > VIEW_DISTANCE) return false
        val hit = level.clip(
            ClipContext(self.eyePosition, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)
        )
        return hit.type == HitResult.Type.MISS || hit.blockPos == BlockPos.containing(point) || hit.location == point
    }

    // Sides of a block that we could click from where we stand.
    fun facesTowards(level: ClientLevel, self: LocalPlayer, pos: BlockPos): List<Direction> {
        val offset = self.eyePosition.subtract(Vec3.atCenterOf(pos))
        return Direction.entries.filter { side ->
            val towards = when (side) {
                Direction.UP -> self.eyeY >= pos.y
                Direction.DOWN -> self.eyeY <= pos.y
                Direction.EAST -> offset.x > 0.5
                Direction.WEST -> offset.x < -0.5
                Direction.SOUTH -> offset.z > 0.5
                Direction.NORTH -> offset.z < -0.5
            }
            val covered = level.getBlockState(pos.relative(side)).isSolidRender
            towards && !covered && !(side == Direction.UP && pos.y >= level.maxY)
        }
    }

    private fun faceCenter(pos: BlockPos, side: Direction): Vec3 = Vec3.atCenterOf(pos).add(side.unitVec3.scale(0.5))
}
