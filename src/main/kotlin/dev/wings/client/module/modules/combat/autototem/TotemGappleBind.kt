package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.Players
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.tags.ItemTags
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.entity.vehicle.VehicleEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AnvilBlock
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.BasePressurePlateBlock
import net.minecraft.world.level.block.BedBlock
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.level.block.CraftingTableBlock
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.FenceGateBlock
import net.minecraft.world.level.block.NoteBlock
import net.minecraft.world.level.block.TrapDoorBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult

// Hold right click with a weapon to get a golden apple in your offhand.
object TotemGappleBind : Module(
    name = "Gapple Bind",
    description = "Holds a golden apple while you hold right click with a weapon.",
    showKeybind = false,
    configKey = "Auto Totem/Gapple Bind"
) {
    val safe = setting(NumberSetting("Safe", 8.0, 0.0, 36.0, 0.5, "hp", "Only above this much health."))
    val pickaxe = setting(BooleanSetting("Pickaxe", true, "Also with a pickaxe."))
    val crystals = setting(BooleanSetting("Crystals", true, "Also with end crystals."))
    val totems = setting(BooleanSetting("Totems", false, "Also with a totem in your main hand, at any health."))

    init {
        setEnabled(true)
    }

    // Turns the mode into Gapple if you are asking for one. Null means no mode, as when right clicking a block.
    fun apply(self: LocalPlayer, mode: AutoTotemItem?): AutoTotemItem? {
        if (mode != null && AutoTotem.isShield(mode)) return mode
        if (!self.isShiftKeyDown && looksAtSomethingUsable(self)) return mode
        return if (isAsking(self)) AutoTotemItem.GAPPLE else mode
    }

    private fun isAsking(self: LocalPlayer): Boolean {
        val minecraft = Minecraft.getInstance()
        if (!enabled || !minecraft.options.keyUse.isDown || minecraft.gui.screen() != null) return false
        if (AutoTotem.item.value == AutoTotemItem.GAPPLE) return false
        val held = self.mainHandItem
        val healthy = Players.health(self) > safe.value || held.`is`(Items.TOTEM_OF_UNDYING)
        // Asking for apples we don't have would stop us from switching to a totem.
        return healthy && matches(held) && TotemInventory.has(self, AutoTotem.itemFor(AutoTotemItem.GAPPLE))
    }

    private fun matches(held: ItemStack): Boolean = when {
        held.`is`(ItemTags.SWORDS) || held.`is`(ItemTags.AXES) -> true
        held.`is`(ItemTags.PICKAXES) -> pickaxe.value
        held.`is`(Items.TOTEM_OF_UNDYING) -> totems.value
        held.`is`(Items.END_CRYSTAL) -> crystals.value
        else -> false
    }

    // Right click already does something here.
    private fun looksAtSomethingUsable(self: LocalPlayer): Boolean {
        return when (val hit = Minecraft.getInstance().hitResult) {
            is BlockHitResult -> {
                val state = self.level().getBlockState(hit.blockPos)
                val block = state.block
                state.hasBlockEntity() || block is BaseEntityBlock || block is CraftingTableBlock ||
                    block is AnvilBlock || block is ButtonBlock || block is BasePressurePlateBlock ||
                    block is BedBlock || block is FenceGateBlock || block is DoorBlock || block is NoteBlock ||
                    block is TrapDoorBlock
            }
            is EntityHitResult -> hit.entity is VehicleEntity || hit.entity is Villager
            else -> false
        }
    }
}
