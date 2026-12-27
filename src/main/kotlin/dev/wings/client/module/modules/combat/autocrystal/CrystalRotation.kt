package dev.wings.client.module.modules.combat

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2

// Turns the player for the server only, by swapping the rotation while the movement packet is made.
object CrystalRotation {
    private const val HOLD_TIME = 500.0

    private val timer = CrystalTimer()
    private var aim: Vec3? = null
    private var cameraRotation: Pair<Float, Float>? = null

    fun reset() {
        aim = null
    }

    fun lookAt(point: Vec3) {
        aim = point
        timer.restart()
    }

    // Stop looking, and look for a new spot, when nothing happened for a while.
    fun tick() {
        if (aim == null) return
        if (!CrystalRotate.enabled) {
            aim = null
        } else if (timer.passed(HOLD_TIME)) {
            aim = null
            CrystalState.spot = null
        }
    }

    // Called by the mixin.
    fun beforeSend(player: LocalPlayer) {
        val direction = aim?.subtract(player.eyePosition) ?: return
        val yaw = Math.toDegrees(atan2(direction.z, direction.x)).toFloat() - 90f
        val pitch = -Math.toDegrees(atan2(direction.y, direction.horizontalDistance())).toFloat()
        cameraRotation = player.yRot to player.xRot
        // Take the short way round instead of jumping by a full turn.
        player.yRot += Mth.wrapDegrees(yaw - player.yRot)
        player.xRot = pitch
    }

    // Called by the mixin.
    fun afterSend(player: LocalPlayer) {
        val (yaw, pitch) = cameraRotation ?: return
        cameraRotation = null
        player.yRot = yaw
        player.xRot = pitch
    }
}
