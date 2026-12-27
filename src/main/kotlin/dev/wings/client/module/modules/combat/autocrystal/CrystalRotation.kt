package dev.wings.client.module.modules.combat

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2

// Turns the player for the server only, by swapping the rotation while the movement packet is made.
object CrystalRotation {
    private const val HOLD_TIME = 500.0
    private const val LOOK_LENGTH = 16.0

    private val timer = CrystalTimer()
    private var aim: Vec3? = null
    private var urgentAim: Vec3? = null

    // Whether the next movement packet will carry our rotation.
    var isTurning = false
        private set
    private var cameraRotation: Pair<Float, Float>? = null

    // Where the last movement packet looked, if we turned for it.
    private var lastDirection: Vec3? = null
    private var isYielding = false

    fun reset() {
        aim = null
        isTurning = false
        isYielding = false
    }

    fun startTick() {
        isTurning = false
    }

    fun lookAt(point: Vec3) {
        aim = point
        timer.restart()
    }

    // Whether another module wants the server to see its rotation first.
    val isUrgent: Boolean
        get() = urgentAim != null

    // For other modules. Only lasts for the next movement packet, and goes before anything Auto Crystal looks at.
    fun lookOnceAt(point: Vec3) {
        urgentAim = point
    }

    // For other modules. Whether the server saw us look at this box, or we didn't turn away from it.
    fun sawLookAt(player: LocalPlayer, box: AABB): Boolean {
        val direction = lastDirection ?: return true
        val eyes = player.eyePosition
        return box.contains(eyes) || box.clip(eyes, eyes.add(direction.normalize().scale(LOOK_LENGTH))).isPresent
    }

    // For other modules. Auto Crystal leaves the next tick to them if it turned in this one.
    fun yieldNextTick() {
        isYielding = isTurning
    }

    fun takeYield(): Boolean = isYielding.also { isYielding = false }

    // Stop looking, and look for a new spot, when nothing happened for a while.
    fun tick() {
        if (aim == null) return
        if (!CrystalRotate.enabled) {
            aim = null
        } else if (timer.passed(HOLD_TIME)) {
            aim = null
            CrystalState.spot = null
        }
        isTurning = aim != null
    }

    // Called by the mixin.
    fun beforeSend(player: LocalPlayer) {
        val point = urgentAim ?: aim.takeIf { isTurning }
        urgentAim = null
        lastDirection = point?.subtract(player.eyePosition)
        val direction = lastDirection ?: return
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
