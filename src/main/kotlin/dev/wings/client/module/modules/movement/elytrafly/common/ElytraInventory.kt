package dev.wings.client.module.modules.movement

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.Items

// Replaces a worn elytra and restocks rockets.
object ElytraInventory {
    private var cooldown = 0

    fun reset() {
        cooldown = 0
    }

    fun tick(player: LocalPlayer) {
        if (cooldown > 0) {
            cooldown--
            return
        }
        val gameMode = Minecraft.getInstance().gameMode ?: return
        // Only touch the player's own inventory, and never with an item on the cursor.
        val menu = player.inventoryMenu
        if (player.containerMenu !== menu || !menu.carried.isEmpty) return
        val inventory = player.inventory

        // Menu slot 6 is the chest, 9-35 the main inventory and 36-44 the hotbar.
        fun click(slot: Int, button: Int, type: ContainerInput) {
            gameMode.handleContainerInput(menu.containerId, slot, button, type, player)
            cooldown = 10
        }

        if (ElytraDurability.replace.value) {
            val threshold = maxOf(ElytraDurability.min.value.toInt(), 2)
            val worn = player.getItemBySlot(EquipmentSlot.CHEST)
            if (worn.`is`(Items.ELYTRA) && worn.maxDamage - worn.damageValue <= threshold) {
                val fresh = (0..35).firstOrNull { index ->
                    val stack = inventory.getItem(index)
                    stack.`is`(Items.ELYTRA) && stack.maxDamage - stack.damageValue > threshold
                }
                if (fresh != null) {
                    if (fresh < 9) {
                        click(6, fresh, ContainerInput.SWAP)
                    } else {
                        click(fresh, 0, ContainerInput.PICKUP)
                        click(6, 0, ContainerInput.PICKUP)
                        click(fresh, 0, ContainerInput.PICKUP)
                    }
                    return
                }
            }
        }

        if (!ElytraRestock.enabled) return
        val target = ElytraRestock.slot.value.toInt() - 1
        if (!inventory.getItem(target).isEmpty) return
        val rockets = (9..35).firstOrNull { inventory.getItem(it).`is`(Items.FIREWORK_ROCKET) } ?: return
        click(rockets, target, ContainerInput.SWAP)
    }
}
