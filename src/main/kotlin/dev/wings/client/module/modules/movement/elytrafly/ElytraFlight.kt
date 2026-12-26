package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import net.minecraft.world.phys.Vec3

// What one flight mode does. Each mode overrides only what it needs.
interface ElytraFlight {
    // Gliding modes can open the elytra with Takeoff. Bounce handles that itself.
    val usesTakeoff: Boolean get() = true

    // Called each tick while the elytra is usable.
    fun onTick(player: LocalPlayer) = Unit

    // Returns the movement to apply while gliding.
    fun adjustMovement(player: LocalPlayer, movement: Vec3): Vec3 = movement

    // Returns the input to use instead of the keyboard's, or null to leave it alone.
    fun forcedInput(player: LocalPlayer, keys: Input): Input? = null

    fun onServerCorrection(player: LocalPlayer) = Unit

    // Clears state that only lasts for one glide.
    fun onGlideEnd() = Unit

    // Clears everything, when the module or mode is switched.
    fun reset() = onGlideEnd()
}
