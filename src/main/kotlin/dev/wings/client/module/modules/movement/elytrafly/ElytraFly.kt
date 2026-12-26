package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.modules.render.Freecam
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import net.minecraft.world.phys.Vec3

object ElytraFly : Module(
    name = "Elytra Fly",
    description = "Better Elytrafly",
    category = ModuleTags.MOVEMENT
) {
    const val TICKS_PER_SECOND = 20.0

    val mode = setting(
        EnumSetting(
            "Fly", ElytraFlyMode.CONTROL, ElytraFlyMode.entries,
            "Control: fly with movement keys. Boost: faster normal gliding. " +
                "Pitch40: dive and climb on autopilot, start high up. Bounce: bounce along flat ground. " +
                "Highway: fly yourself along the nearest axis or diagonal."
        )
    )

    val autoTakeoff = setting(BooleanSetting("Takeoff", true, "Hold jump to open the elytra once you fall."))
        .apply { visibleIf = { mode.value != ElytraFlyMode.BOUNCE } }
    val autoPilot = setting(BooleanSetting("Auto Pilot", false, "Hold forward for you while gliding."))
        .apply { visibleIf = { mode.value == ElytraFlyMode.CONTROL || mode.value == ElytraFlyMode.BOOST } }

    init {
        val flying = arrayOf(ElytraFlyMode.CONTROL, ElytraFlyMode.HIGHWAY)
        val rockets = arrayOf(ElytraFlyMode.BOOST, ElytraFlyMode.PITCH40)
        group(ElytraSpeed, *flying)
        group(ElytraAntiSlam, *flying)
        group(ElytraHeight, *flying)
        group(ElytraSafety, *flying)
        group(ElytraAvoid, *flying)
        group(ElytraHighway, ElytraFlyMode.HIGHWAY)
        group(ElytraBoost, ElytraFlyMode.BOOST)
        group(ElytraPitch40, ElytraFlyMode.PITCH40)
        group(ElytraBounce, ElytraFlyMode.BOUNCE)
        group(ElytraFireworks, *rockets)
        subModule(ElytraRestock)
        subModule(ElytraDurability)
        mode.onChange { resetState() }
    }

    override fun onEnable() = resetState()

    override fun onTick() {
        val player = Minecraft.getInstance().player ?: return
        val flight = mode.value.flight
        ElytraGlide.tickCooldown()
        ElytraRockets.tickCooldown()
        BounceFlight.tickPause()
        if (!player.isFallFlying) flight.onGlideEnd()

        // Runs before the durability check, so that a worn elytra can be replaced.
        ElytraInventory.tick(player)
        if (Freecam.isActive() || !ElytraGlide.canUseElytra(player)) return

        if (flight.usesTakeoff) ElytraGlide.tick(player)
        flight.onTick(player)
    }

    // Called by the input mixin.
    fun forcedInput(keys: Input): Input? {
        val player = Minecraft.getInstance().player ?: return null
        if (!enabled || !ElytraGlide.canUseElytra(player)) return null
        return mode.value.flight.forcedInput(player, keys)
    }

    // Called for every self-movement of the local player; returns the movement to apply.
    fun adjustMovement(player: LocalPlayer, movement: Vec3): Vec3 {
        if (!enabled || !player.isFallFlying || !ElytraGlide.canUseElytra(player)) return movement
        val adjusted = mode.value.flight.adjustMovement(player, movement)
        if (adjusted !== movement) player.deltaMovement = adjusted
        return adjusted
    }

    // Called when the server corrects the player's position.
    fun onServerCorrection() {
        if (!enabled) return
        val player = Minecraft.getInstance().player ?: return
        mode.value.flight.onServerCorrection(player)
    }

    private fun resetState() {
        ElytraGlide.reset()
        ElytraRockets.reset()
        ElytraInventory.reset()
        ElytraFlyMode.entries.forEach { it.flight.reset() }
    }

    // Adds a sub-module that only shows in the given flight modes.
    private fun group(module: Module, vararg modes: ElytraFlyMode) {
        subModule(module).visibleIf = { mode.value in modes }
    }
}
