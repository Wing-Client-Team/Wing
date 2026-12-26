package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import kotlin.math.roundToInt

object BounceFlight : ElytraFlight {
    private var pauseTicks = 0

    override val usesTakeoff = false

    // Counts down even while the elytra is unusable.
    fun tickPause() {
        if (pauseTicks > 0) pauseTicks--
    }

    override fun reset() {
        pauseTicks = 0
    }

    override fun onServerCorrection(player: LocalPlayer) {
        pauseTicks = ElytraBounce.pause.value.toInt()
        player.stopFallFlying()
    }

    override fun forcedInput(player: LocalPlayer, keys: Input): Input? {
        if (pauseTicks > 0 || !(ElytraBounce.autoJump.value || keys.jump())) return null

        val run = ElytraBounce.autoRun.value
        return Input(
            run || keys.forward(), !run && keys.backward(), keys.left(), keys.right(),
            true, keys.shift(), run || keys.sprint()
        )
    }

    override fun onTick(player: LocalPlayer) {
        if (pauseTicks > 0) return

        // The input already includes the forced jump when Auto Jump is on.
        if (!player.input.keyPresses.jump()) return

        when (ElytraBounce.yaw.value) {
            BounceYawLock.SNAP_45 -> player.yRot = (player.yRot / 45f).roundToInt() * 45f
            BounceYawLock.CUSTOM -> player.yRot = ElytraBounce.angle.value.toFloat()
            BounceYawLock.OFF -> Unit
        }
        player.xRot = ElytraBounce.pitch.value.toFloat()
        player.isSprinting = ElytraBounce.airSprint.value || !player.isFallFlying || player.onGround()

        if (!player.onGround() && !player.isFallFlying) {
            ElytraGlide.start(player)
        }
    }
}
