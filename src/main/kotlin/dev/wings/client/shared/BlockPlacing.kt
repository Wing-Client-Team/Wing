package dev.wings.client.shared

import dev.wings.mixin.player.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Input
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.AbstractBedBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.level.block.CakeBlock
import net.minecraft.world.level.block.CandleCakeBlock
import net.minecraft.world.level.block.CaveVines
import net.minecraft.world.level.block.ComposterBlock
import net.minecraft.world.level.block.DiodeBlock
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.DragonEggBlock
import net.minecraft.world.level.block.FenceGateBlock
import net.minecraft.world.level.block.FlowerPotBlock
import net.minecraft.world.level.block.LeverBlock
import net.minecraft.world.level.block.NoteBlock
import net.minecraft.world.level.block.RedstoneWireBlock
import net.minecraft.world.level.block.RespawnAnchorBlock
import net.minecraft.world.level.block.SweetBerryBushBlock
import net.minecraft.world.level.block.TrapDoorBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

// How picky a module is about where to click. Air: also works without a block next to it.
class PlaceRules(val strictDirection: Boolean = false, val raytrace: Boolean = false, val air: Boolean = false) {
    fun withoutAir() = PlaceRules(strictDirection, raytrace)
}

// How to place one block. Sneaks: the block we click on would do something else otherwise.
class PlaceClick(val pos: BlockPos, val hit: BlockHitResult, val lookAt: Vec3, val sneaks: Boolean)

// Everything about clicking on blocks to place new ones.
object BlockPlacing {
    private const val VIEW_DISTANCE = 128.0
    private const val NEARBY = 16.0
    private const val LOOK_LENGTH = 5.0
    private const val LOOK_TOLERANCE = 0.01
    private val CORNERS = listOf(0.05, 0.95)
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

    // The space a block takes up there. Blocks without a shape take up all of it.
    fun boxOf(level: ClientLevel, block: Block?, pos: BlockPos): AABB {
        val shape = block?.defaultBlockState()?.getCollisionShape(level, BlockPos.ZERO, CollisionContext.empty())
        if (shape == null || shape.isEmpty) return AABB(pos)
        val size = shape.bounds()
        val center = Vec3.atBottomCenterOf(pos).add(0.0, size.ysize / 2.0, 0.0)
        return AABB.ofSize(center, size.xsize, size.ysize, size.zsize)
    }

    // Whether nothing is in the way of that block. Doesn't look for something to click on.
    // Free: the block that is there now will be gone.
    fun hasRoom(
        level: ClientLevel, pos: BlockPos, block: Block?, ignoreCrystals: Boolean = false, isFree: Boolean = false
    ): Boolean {
        if (!isFree && !level.getBlockState(pos).canBeReplaced()) return false
        if (!level.worldBorder.isWithinBounds(pos)) return false
        if (!level.isInWorldBounds(pos)) return false
        val shape = block?.defaultBlockState()?.getCollisionShape(level, pos, CollisionContext.empty())
        if (shape != null && shape.isEmpty) return true
        val box = boxOf(level, block, pos)
        return level.getEntities(null as Entity?, box).none { entity ->
            blocks(entity) && !(ignoreCrystals && entity is EndCrystal) && Feet.overlap(box, entity.boundingBox)
        }
    }

    private fun blocks(entity: Entity): Boolean = when (entity) {
        is ItemEntity, is ExperienceOrb, is ItemFrame, is ThrownExperienceBottle, is AbstractArrow -> false
        else -> true
    }

    // Same as findSupport above, but also uses blocks we placed a moment ago. Blocks that do something when
    // clicked come last.
    fun findSupport(level: ClientLevel, self: LocalPlayer, pos: BlockPos, rules: PlaceRules): Direction? {
        val sides = SUPPORT_ORDER.filter { side ->
            val neighbor = pos.relative(side)
            val isSolid = !level.getBlockState(neighbor).canBeReplaced() || PlacedBlocks.isNew(neighbor)
            isSolid && level.isInsideBuildHeight(neighbor) &&
                (!rules.strictDirection || side.opposite in facesTowards(level, self, neighbor)) &&
                (!rules.raytrace || corners(neighbor).any { canSee(level, self, it) })
        }
        return sides.firstOrNull { !reactsToClick(level, pos.relative(it)) } ?: sides.firstOrNull()
    }

    // A place for a block to click on, if there is nothing next to this one yet.
    fun findScaffold(
        level: ClientLevel, self: LocalPlayer, pos: BlockPos, distance: Int, rules: PlaceRules
    ): BlockPos? {
        return (1..distance).asSequence()
            .flatMap { steps -> SUPPORT_ORDER.asSequence().map { pos.relative(it, steps) } }
            .firstOrNull { spot ->
                findSupport(level, self, spot, rules) != null &&
                    level.getEntitiesOfClass(Player::class.java, AABB(spot)).isEmpty()
            }
    }

    // Returns null if the rules don't allow it.
    fun clickFor(level: ClientLevel, self: LocalPlayer, pos: BlockPos, rules: PlaceRules): PlaceClick? {
        val support = findSupport(level, self, pos, rules)
        if (support != null) {
            val neighbor = pos.relative(support)
            val hit = BlockHitResult(faceCenter(pos, support), support.opposite, neighbor, false)
            return PlaceClick(pos, hit, hit.location, reactsToClick(level, neighbor))
        }
        // Once the server has placed it, the same click would put another block on top.
        if (!rules.air || PlacedBlocks.isWaiting(pos)) return null
        val center = Vec3.atCenterOf(pos)
        if (rules.raytrace && !canSee(level, self, center)) return null
        val side = facesTowards(level, self, pos).firstOrNull() ?: Direction.DOWN
        return PlaceClick(pos, BlockHitResult(faceCenter(pos, side), side, pos, false), center, false)
    }

    // Clicks for the server only. We see the block once the server has placed it, so a crystal that we don't know
    // about yet can't leave us with a block that isn't there.
    fun click(level: ClientLevel, self: LocalPlayer, click: PlaceClick) {
        val gameMode = Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor ?: return
        val hand = InteractionHand.MAIN_HAND
        val swing = self.getItemInHand(hand).interactAnimation
        val keys = self.input.keyPresses
        val sneaks = click.sneaks && !keys.shift()
        if (sneaks) self.connection.send(ServerboundPlayerInputPacket(sneaking(keys)))
        gameMode.`wing$ensureHasSentCarriedItem`()
        gameMode.`wing$startPrediction`(level) { sequence -> ServerboundUseItemOnPacket(hand, click.hit, sequence) }
        if (sneaks) self.connection.send(ServerboundPlayerInputPacket(keys))
        self.swing(hand, swing, false)
    }

    // Whether this block is the first thing we would hit in that direction.
    fun isInView(level: ClientLevel, self: LocalPlayer, pos: BlockPos, direction: Vec3): Boolean {
        val eyes = self.eyePosition
        val end = eyes.add(direction.normalize().scale(LOOK_LENGTH))
        val hit = level.clip(ClipContext(eyes, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self))
        val points = PlacedBlocks.new.mapNotNull { AABB(it).clip(eyes, end).orElse(null) } + hit.location
        val first = points.minBy { it.distanceToSqr(eyes) }
        return AABB(pos).inflate(LOOK_TOLERANCE).contains(first)
    }

    // Whether a click opens it, uses it or changes it instead of placing something.
    fun reactsToClick(level: ClientLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        val block = state.block
        return state.hasBlockEntity() || state.getMenuProvider(level, pos) != null || block is AbstractBedBlock ||
            block is RespawnAnchorBlock || block is DoorBlock || block is TrapDoorBlock || block is FenceGateBlock ||
            block is ButtonBlock || block is LeverBlock || block is DiodeBlock || block is RedstoneWireBlock ||
            block is NoteBlock || block is ComposterBlock || block is CakeBlock || block is CandleCakeBlock ||
            block is DragonEggBlock || block is FlowerPotBlock || block is SweetBerryBushBlock || block is CaveVines
    }

    // Breaks things like torches that need no time.
    fun breakSoft(self: LocalPlayer, pos: BlockPos) {
        val start = ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK
        val stop = ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK
        for (action in listOf(start, stop)) {
            self.connection.send(ServerboundPlayerActionPacket(action, pos, Direction.DOWN))
        }
    }

    private fun sneaking(keys: Input): Input {
        return Input(keys.forward(), keys.backward(), keys.left(), keys.right(), keys.jump(), true, keys.sprint())
    }

    private fun corners(pos: BlockPos): List<Vec3> {
        val corner = Vec3.atLowerCornerOf(pos)
        return CORNERS.flatMap { x -> CORNERS.flatMap { y -> CORNERS.map { z -> corner.add(x, y, z) } } }
    }

    private fun faceCenter(pos: BlockPos, side: Direction): Vec3 = Vec3.atCenterOf(pos).add(side.unitVec3.scale(0.5))
}
