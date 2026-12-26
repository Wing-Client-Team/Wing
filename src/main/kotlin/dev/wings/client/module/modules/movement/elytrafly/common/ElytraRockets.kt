package dev.wings.client.module.modules.movement

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.Items

object ElytraRockets {
    private var cooldown = 0

    fun tickCooldown() {
        if (cooldown > 0) cooldown--
    }

    fun reset() {
        cooldown = 0
    }

    fun use(player: LocalPlayer) {
        if (!ElytraFireworks.enabled || cooldown > 0 || player.isUsingItem) return
        val gameMode = Minecraft.getInstance().gameMode ?: return

        if (player.offhandItem.`is`(Items.FIREWORK_ROCKET)) {
            gameMode.useItem(player, InteractionHand.OFF_HAND)
        } else {
            val inventory = player.inventory
            val slot = (0..8).firstOrNull { inventory.getItem(it).`is`(Items.FIREWORK_ROCKET) } ?: return
            val previous = inventory.selectedSlot
            inventory.selectedSlot = slot
            gameMode.useItem(player, InteractionHand.MAIN_HAND)
            inventory.selectedSlot = previous
        }
        cooldown = (ElytraFireworks.delay.value * ElytraFly.TICKS_PER_SECOND).toInt()
    }
}
