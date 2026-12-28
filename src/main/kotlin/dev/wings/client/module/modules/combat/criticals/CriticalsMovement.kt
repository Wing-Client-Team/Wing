package dev.wings.client.module.modules.combat

import dev.wings.client.shared.ServerMovement
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.BooleanOp
import net.minecraft.world.phys.shapes.Shapes
import kotlin.math.abs
import kotlin.math.min

// Makes the server think that we fall. It takes one position per tick, so most modes go up in one tick
// and down in the next. The hit has to come right after we went down.
object CriticalsMovement {
    // How far above our real height we go up to, and then down to.
    private class Heights(val up: Double, val down: Double)

    private val PACKET = Heights(0.0625101, 0.0)
    private val NCP = Heights(0.11, 0.0000013579)
    private val NCP_WEB = Heights(0.0625101, 0.0)
    private val ANARCHY = Heights(0.0626, 0.0455)

    // In the air, this is enough of a fall.
    private const val GRIM_DROP = 0.000001

    // 2b2t also looks up and down a little.
    private const val TURN = 0.0086f
    private const val STRAIGHT_UP = 90f

    private const val FEET_HEIGHT = 0.10000000149
    private const val FEET_INSET = 0.0625

    // The server ignores touching blocks by less than this.
    private const val TOUCHING = 1.0E-5

    // What we did in the last tick.
    private var raised: Heights? = null
    private var isUsedUp = false

    // What we do in this tick. Whether the hit can follow, or null if nobody asked yet.
    private var isReady: Boolean? = null
    private var raising: Heights? = null
    private var isLowering = false
    private var turn: Float? = null

    // Whether we are in a place where the mode works.
    fun canFall(self: LocalPlayer): Boolean {
        val mode = Criticals.mode.value
        val isAnarchy = mode == CriticalsMode.ANARCHY
        if ((Criticals.pauseOnMove.value || isAnarchy) && (self.xxa != 0f || self.zza != 0f)) return false
        if (isAnarchy) return self.onGround() && areFeetInBlock(self)
        if (mode == CriticalsMode.GRIM && !self.onGround()) return true
        return self.onGround() && self.verticalCollision && !self.isInLava && !self.isInWater
    }

    // Changes the next movement packet. Returns whether the hit can follow it, even if it won't be critical.
    fun prepare(self: LocalPlayer): Boolean = isReady ?: decide(self).also { isReady = it }

    // Goes up already, for a hit that is ready in the next tick. Returns whether it did.
    fun prepareEarly(self: LocalPlayer): Boolean {
        if (Criticals.mode.value == CriticalsMode.GRIM || raised != null || isUsedUp) return false
        return !prepare(self)
    }

    // Whether the next movement packet is needed for a hit.
    val isBusy: Boolean
        get() = raised != null || raising != null || isLowering

    fun reset() {
        CriticalsJump.reset()
        raised = null
        isUsedUp = false
        isReady = null
        raising = null
        isLowering = false
        turn = null
    }

    fun afterSend(self: LocalPlayer) {
        val wasSent = ServerMovement.wasChanged
        raised = raising.takeIf { wasSent }
        CriticalsJump.tick()
        if (raised != null) CriticalsJump.start(self)
        // If something kept the last try from working, don't hold back the hit any longer.
        isUsedUp = isLowering || (raising != null && !wasSent)
        isReady = null
        raising = null
        isLowering = false
        turn = null
    }

    private fun decide(self: LocalPlayer): Boolean {
        if (Criticals.mode.value == CriticalsMode.GRIM) {
            val last = ServerMovement.lastY ?: return true
            // Once we fell, keep the height until the hit. If we went down more every tick, the server would
            // move us back into the ground after a while, and we would fall into it again and again.
            val hasFallen = ServerMovement.wasChanged && !ServerMovement.lastOnGround && last < self.y
            lower(self, min(self.y, if (hasFallen) last else last - GRIM_DROP), 0f)
            return true
        }
        raised?.let {
            isLowering = true
            lower(self, self.y + it.down, -TURN)
            return true
        }
        if (isUsedUp) return true
        val heights = when (Criticals.mode.value) {
            CriticalsMode.NCP -> if (isInWeb(self)) NCP_WEB else NCP
            CriticalsMode.ANARCHY -> ANARCHY
            else -> PACKET
        }
        if (!moveTo(self, self.y + heights.up, TURN)) return true
        raising = heights
        return false
    }

    // Going up would make the server forget the fall, for example after a step or a jump.
    private fun lower(self: LocalPlayer, y: Double, turn: Float) {
        val last = ServerMovement.lastY ?: return
        if (y <= last) moveTo(self, y, turn)
    }

    private fun moveTo(self: LocalPlayer, y: Double, turn: Float): Boolean {
        if (wouldBeMovedBack(self, y)) return false
        ServerMovement.change(y, onGround = false)
        this.turn = when (Criticals.mode.value) {
            CriticalsMode.GRIM -> 0f
            CriticalsMode.ANARCHY -> turn
            else -> null
        }
        return true
    }

    // Called by the mixin for the normal movement packet. Grim and 2b2t always send where we look too.
    fun adjust(self: LocalPlayer, packet: ServerboundMovePlayerPacket): ServerboundMovePlayerPacket {
        val turn = turn
        if (turn == null || !ServerMovement.wasChanged || !packet.hasPosition()) return packet
        val limit = STRAIGHT_UP - abs(turn)
        return ServerboundMovePlayerPacket.PosRot(
            packet.getX(self.x), packet.getY(self.y), packet.getZ(self.z), packet.getYRot(self.yRot),
            packet.getXRot(self.xRot).coerceIn(-limit, limit) + turn, packet.isOnGround, packet.horizontalCollision()
        )
    }

    // The same check as on the server: it moves us back if we touch a block that we didn't touch before.
    private fun wouldBeMovedBack(self: LocalPlayer, y: Double): Boolean {
        val box = self.boundingBox
        val before = box.move(self.xo - self.x, (ServerMovement.lastY ?: self.yo) - self.y, self.zo - self.z)
        val after = box.move(0.0, y - self.y, 0.0).deflate(TOUCHING)
        val beforeShape = Shapes.create(before.deflate(TOUCHING))
        return self.level().getPreMoveCollisions(self, after, before.bottomCenter).any {
            !Shapes.joinIsNotEmpty(it, beforeShape, BooleanOp.AND)
        }
    }

    // Slabs, carpets and so on. Only looks at the block, not at how far its shape goes.
    private fun areFeetInBlock(self: LocalPlayer): Boolean {
        val box = self.boundingBox
        val y = self.y + FEET_HEIGHT
        val feet = AABB(box.minX, y, box.minZ, box.maxX - FEET_INSET, y, box.maxZ - FEET_INSET)
        return BlockPos.betweenClosedStream(feet).anyMatch {
            !self.level().getBlockState(it).getCollisionShape(self.level(), it).isEmpty
        }
    }

    private fun isInWeb(self: LocalPlayer): Boolean {
        return BlockPos.betweenClosedStream(self.boundingBox).anyMatch {
            self.level().getBlockState(it).`is`(Blocks.COBWEB)
        }
    }
}
