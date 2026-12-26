package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer

object Pitch40Flight : ElytraFlight {
    private var diving = true
    private var peakY: Double? = null
    private var targetPitch = 0f

    override fun onGlideEnd() {
        diving = true
        peakY = null
        targetPitch = 0f
    }

    override fun onServerCorrection(player: LocalPlayer) = onGlideEnd()

    override fun onTick(player: LocalPlayer) {
        if (!player.isFallFlying) return

        val peak = maxOf(peakY ?: player.y, player.y)
        peakY = peak

        if (diving) {
            targetPitch = minOf(targetPitch + ElytraPitch40.ease.value.toFloat(), ElytraPitch40.dive.value.toFloat())
            if (peak - player.y >= ElytraPitch40.depth.value) diving = false
        } else {
            targetPitch = maxOf(targetPitch - ElytraPitch40.pullUp.value.toFloat(), ElytraPitch40.climb.value.toFloat())
            if (targetPitch <= ElytraPitch40.climb.value.toFloat()) {
                diving = true
                // Measure the next dive from the top of this climb.
                peakY = player.y
            }
            ElytraRockets.use(player)
        }
        player.xRot = targetPitch
    }
}
