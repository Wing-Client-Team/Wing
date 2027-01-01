package dev.wings.client.shared

import dev.wings.mixin.player.LocalPlayerAccessor
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2

// Who gets to turn us if several modules want to in the same tick.
enum class RotationPriority {
    // Only needs to look now and then, and can ask for a tick of its own.
    LOW,
    NORMAL,

    // Has just this moment to do something.
    HIGH
}

// Turns the player for the server only, by swapping the rotation while the movement packet is made.
// The server sees one rotation per tick, so ask for it every tick, before that packet is sent.
// Anything that needs the rotation has to go through PacketQueue.hold.
object Rotations {
    private const val LOOK_LENGTH = 16.0

    private class Look(val point: Vec3, val priority: RotationPriority)

    private var next: Look? = null
    private var last: Look? = null
    private var lastDirection: Vec3? = null
    private var cameraRotation: Pair<Float, Float>? = null
    private var reserveNext = false

    // Whether the next movement packet will carry one of our rotations.
    val isTurning: Boolean
        get() = next != null

    // Whether a module with a low priority needs this tick, so the others should do nothing that needs a rotation.
    var isReserved = false
        private set

    fun lookAt(point: Vec3, priority: RotationPriority = RotationPriority.NORMAL) {
        if (next?.let { it.priority > priority } != true) next = Look(point, priority)
    }

    // Whether another module turned us away from this box in the last movement packet.
    fun wasOverruled(self: LocalPlayer, box: AABB, priority: RotationPriority): Boolean {
        val direction = lastDirection
        if (direction == null || last?.let { it.priority > priority } != true) return false
        val eyes = self.eyePosition
        val sawIt = box.contains(eyes) || box.clip(eyes, eyes.add(direction.normalize().scale(LOOK_LENGTH))).isPresent
        return !sawIt
    }

    // Asks modules with a normal priority not to turn in the next tick.
    fun reserveNextTick() {
        reserveNext = true
    }

    // Turns for the server right away, without a movement packet. Does nothing if it already sees us look there.
    // Only for actions that can't wait. To do several things in one tick, use PacketQueue.hold with a point.
    fun sendNow(self: LocalPlayer, point: Vec3) {
        val (yaw, pitch) = towards(self, point)
        val known = self as LocalPlayerAccessor
        val turn = Mth.wrapDegrees(yaw - known.`wing$getLastSentYaw`())
        if (turn == 0f && pitch == known.`wing$getLastSentPitch`()) return
        val newYaw = known.`wing$getLastSentYaw`() + turn
        self.connection.send(
            ServerboundMovePlayerPacket.Rot(newYaw, pitch, ServerMovement.lastOnGround, self.horizontalCollision)
        )
        // Otherwise the game would think that the server still sees the old one.
        known.`wing$setLastSentYaw`(newYaw)
        known.`wing$setLastSentPitch`(pitch)
    }

    // The direction the server saw last.
    fun lastSentDirection(self: LocalPlayer): Vec3 {
        val known = self as LocalPlayerAccessor
        return Vec3.directionFromRotation(known.`wing$getLastSentPitch`(), known.`wing$getLastSentYaw`())
    }

    private fun towards(self: LocalPlayer, point: Vec3): Pair<Float, Float> {
        val direction = point.subtract(self.eyePosition)
        val yaw = Math.toDegrees(atan2(direction.z, direction.x)).toFloat() - 90f
        return yaw to -Math.toDegrees(atan2(direction.y, direction.horizontalDistance())).toFloat()
    }

    internal fun startTick() {
        next = null
        isReserved = reserveNext
        reserveNext = false
    }

    internal fun beforeSend(self: LocalPlayer) {
        last = next
        next = null
        lastDirection = last?.point?.subtract(self.eyePosition)
        val (yaw, pitch) = towards(self, last?.point ?: return)
        cameraRotation = self.yRot to self.xRot
        // Take the short way round instead of jumping by a full turn.
        self.yRot += Mth.wrapDegrees(yaw - self.yRot)
        self.xRot = pitch
    }

    internal fun afterSend(self: LocalPlayer) {
        val (yaw, pitch) = cameraRotation ?: return
        cameraRotation = null
        self.yRot = yaw
        self.xRot = pitch
    }
}
