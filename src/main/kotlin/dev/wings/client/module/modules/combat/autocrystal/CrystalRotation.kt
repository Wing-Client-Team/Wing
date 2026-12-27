package dev.wings.client.module.modules.combat

import dev.wings.client.shared.Rotations
import dev.wings.client.shared.Timer
import net.minecraft.world.phys.Vec3

// Keeps looking at the last crystal for a while.
object CrystalRotation {
    private const val HOLD_TIME = 500.0

    private val timer = Timer()
    private var aim: Vec3? = null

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
        aim?.let { Rotations.lookAt(it) }
    }
}
