package dev.wings.client.module.modules.movement

import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity

object ElytraGlide {
    private const val TAKEOFF_RETRY_TICKS = 5
    private var takeoffCooldown = 0

    fun canUseElytra(player: LocalPlayer): Boolean {
        if (player.abilities.flying || player.isPassenger || player.isInWater) return false
        if (player.onClimbable() || player.hasEffect(MobEffects.LEVITATION)) return false
        val minimum = ElytraDurability.min.value.toInt()
        return EquipmentSlot.entries.any { slot ->
            val stack = player.getItemBySlot(slot)
            LivingEntity.canGlideUsing(stack, slot) &&
                (minimum == 0 || !stack.isDamageableItem || stack.maxDamage - stack.damageValue > minimum)
        }
    }

    fun start(player: LocalPlayer) {
        player.startFallFlying()
        player.connection.send(
            ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING)
        )
    }

    fun tickCooldown() {
        if (takeoffCooldown > 0) takeoffCooldown--
    }

    fun reset() {
        takeoffCooldown = 0
    }

    fun tick(player: LocalPlayer) {
        if (!ElytraFly.autoTakeoff.value || !player.input.keyPresses.jump()) return
        if (player.onGround() || player.isFallFlying || player.deltaMovement.y >= 0.0) return
        if (takeoffCooldown > 0) return

        takeoffCooldown = TAKEOFF_RETRY_TICKS
        start(player)
    }
}
