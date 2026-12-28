package dev.wings.client.shared

import net.minecraft.client.player.LocalPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block

// Blocks in the hotbar that crystals can't blow up.
object StrongBlocks {
    private const val BLAST_RESISTANCE = 600f

    // Obsidian comes first.
    fun find(self: LocalPlayer, onlyObsidian: Boolean = false): Int? {
        val obsidian = ItemSwap.findHotbar(self) { it.`is`(Items.OBSIDIAN) }
        return if (obsidian != null || onlyObsidian) obsidian else ItemSwap.findHotbar(self, ::isStrong)
    }

    fun blockOf(stack: ItemStack): Block? = (stack.item as? BlockItem)?.block

    private fun isStrong(stack: ItemStack): Boolean {
        val block = blockOf(stack) ?: return false
        // Anvils would fall down.
        return block.explosionResistance >= BLAST_RESISTANCE && !block.defaultBlockState().`is`(BlockTags.ANVIL)
    }
}
