package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.Feet
import dev.wings.client.shared.Holes
import dev.wings.client.shared.MovementPrediction
import dev.wings.client.shared.PlaceRules
import dev.wings.client.shared.StrongBlocks
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor

object Surround : PlaceModule("Surround", "Places blocks around your feet to protect you from crystals.") {
    private const val SCAFFOLD_DISTANCE = 2
    private const val SLOW = 10.0
    private const val HEIGHT_WEIGHT = 0.001
    private const val ONE_CELL = 4
    private val SIDES = listOf(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH, Direction.DOWN)

    // The scaffold has to be placed first.
    private class Spot(val pos: BlockPos, val scaffold: BlockPos?)

    private val sequential = setting(BooleanSetting("Sequential", true, "Place as soon as any block changes."))
    private val center = setting(BooleanSetting("Center", true, "Move to the middle of the block when turned on."))
    private val flatten = setting(BooleanSetting("Flatten", true, "Also place blocks below you."))
    private val onlyObsidian = setting(BooleanSetting("Only Obsidian", false, "Don't use other strong blocks."))

    init {
        finishSettings()
    }

    override val isSequential: Boolean
        get() = sequential.value

    override fun onEnable() {
        super.onEnable()
        val self = Minecraft.getInstance().player ?: return
        val level = Minecraft.getInstance().level ?: return
        if (center.value) moveToCenter(level, self)
    }

    override fun findBlock(self: LocalPlayer): Int? = StrongBlocks.find(self, onlyObsidian.value)

    override fun findPositions(level: ClientLevel, self: LocalPlayer, block: Block?): List<BlockPos> {
        val spots = mutableListOf<Spot>()
        collect(level, self, block ?: Blocks.OBSIDIAN, Feet.cell(self), HashSet(), spots)
        return sorted(level, self, spots).flatMap { listOfNotNull(it.scaffold, it.pos) }.distinct()
    }

    // If more than one block is under us, we would need more blocks than necessary.
    private fun moveToCenter(level: ClientLevel, self: LocalPlayer) {
        if (!self.onGround() || Holes.isInHole(level, self) || Feet.around(self).size <= ONE_CELL) return
        val target = Vec3(floor(self.x) + 0.5, self.y, floor(self.z) + 0.5)
        val way = target.subtract(self.position()).scale(0.5)
        self.setDeltaMovement(way.x, self.deltaMovement.y, way.z)
        self.setPos(target)
    }

    // Goes around everyone who sticks out into the blocks next to us.
    private fun collect(
        level: ClientLevel, self: LocalPlayer, block: Block, base: BlockPos, checked: MutableSet<BlockPos>,
        spots: MutableList<Spot>
    ) {
        checked += base
        for (side in SIDES) {
            val pos = base.relative(side)
            val isFloor = side == Direction.DOWN
            if (isFloor && !needsFloor(level, self, pos)) continue
            val state = level.getBlockState(pos)
            val isFree = state.canBeReplaced() || expectsBreak(self, pos)
            val box = BlockPlacing.boxOf(level, block, pos)
            val isSoft = !isFree && state.getDestroySpeed(level, pos) == 0f
            if (isSoft) spots += Spot(pos, null)
            // Protected already, unless we are stuck in it.
            if (!isFree && !Feet.overlap(box, self.boundingBox)) continue
            val isOccupied = level.getEntitiesOfClass(LivingEntity::class.java, box)
                .any { Feet.overlap(box, it.boundingBox) }
            if (isOccupied && !isFloor && pos !in checked) collect(level, self, block, pos, checked, spots)
            if (isFree) spots += Spot(pos, findScaffold(level, self, pos))
        }
    }

    private fun findScaffold(level: ClientLevel, self: LocalPlayer, pos: BlockPos): BlockPos? {
        val rules = PlaceRules(strictDirection = strictDirection.value)
        if (BlockPlacing.findSupport(level, self, pos, rules) != null) return null
        return BlockPlacing.findScaffold(level, self, pos, SCAFFOLD_DISTANCE, rules)
    }

    // In the air, we may want to fall into that hole.
    private fun needsFloor(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Boolean {
        return flatten.value && !self.isVisuallySwimming && !SpeedMine.hasJustBroken(pos) &&
            (self.onGround() || !Holes.isHole(level, pos))
    }

    // Starts where we are going, or where we look if we are slow.
    private fun sorted(level: ClientLevel, self: LocalPlayer, spots: List<Spot>): List<Spot> {
        val isSlow = Feet.speed(self) <= SLOW
        val yaw = if (isSlow) self.yRot else yawOf(MovementPrediction.motion(self))
        val cell = Feet.cell(self)
        val byDistance = isSlow && Feet.isInPartialBlock(level, self)
        return spots.sortedBy { spot ->
            if (byDistance && spot.pos.y == cell.y) {
                spot.pos.distSqr(cell)
            } else {
                val towards = yawOf(Vec3.atCenterOf(spot.pos).subtract(self.eyePosition))
                // The lower one first if both are in the same direction.
                abs(Mth.wrapDegrees(towards - yaw)) + spot.pos.y * HEIGHT_WEIGHT
            }
        }
    }

    private fun yawOf(direction: Vec3): Float = Math.toDegrees(atan2(direction.z, direction.x)).toFloat() - 90f
}
