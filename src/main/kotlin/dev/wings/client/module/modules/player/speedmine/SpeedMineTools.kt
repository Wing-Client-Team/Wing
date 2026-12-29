package dev.wings.client.module.modules.player

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.effect.MobEffectUtil
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.pow

// Works out how fast tools mine.
object SpeedMineTools {
    // The server wants 0.7. A bit more, as it may be a few ticks behind.
    private const val SAFELY_MINED = 0.75f

    fun canBreak(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        if (state.isAir || state.getShape(level, pos).isEmpty) return false
        return self.isCreative || state.getDestroySpeed(level, pos) >= 0f
    }

    // The slot with the fastest tool, counting Efficiency. Prefers the one we already hold.
    fun fastestSlot(self: LocalPlayer, state: BlockState): Int {
        val slots = if (MineSwapGroup.usesInventory) Inventory.INVENTORY_SIZE else Inventory.getSelectionSize()
        val held = self.inventory.selectedSlot
        return (listOf(held) + (0 until slots)).maxBy { toolSpeed(self.inventory.getItem(it), state, true) }
    }

    // How much of the block gets mined in a tick, from 0 to 1. Efficiency always counts if we will hold the tool.
    fun progressPerTick(
        level: ClientLevel, self: LocalPlayer, pos: BlockPos, slot: Int,
        onGround: Boolean = self.onGround(), willHold: Boolean = false
    ): Float {
        val state = level.getBlockState(pos)
        val hardness = state.getDestroySpeed(level, pos)
        if (hardness < 0f) return 0f
        val stack = self.inventory.getItem(slot)
        val tooLate = MineSwapGroup.isSilent && MineSwapGroup.efficiency.value == MineEfficiency.SLOW &&
            slot != self.inventory.selectedSlot && !willHold
        val speed = toolSpeed(stack, state, !tooLate) * playerSpeed(self, onGround)
        val isRightTool = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state)
        return speed / hardness / if (isRightTool) 30f else 100f
    }

    // Whether the server would break the block even if it didn't notice Efficiency yet.
    fun isMinedWithoutEfficiency(level: ClientLevel, self: LocalPlayer, target: MinedBlock, slot: Int): Boolean {
        val state = target.state ?: level.getBlockState(target.pos)
        val stack = self.inventory.getItem(slot)
        val hardness = state.getDestroySpeed(level, target.pos)
        if (hardness < 0f) return false
        val isRightTool = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state)
        val perTick = toolSpeed(stack, state, false) * playerSpeed(self, self.onGround()) / hardness /
            if (isRightTool) 30f else 100f
        return perTick * target.age >= SAFELY_MINED
    }

    private fun toolSpeed(stack: ItemStack, state: BlockState, efficiency: Boolean): Float {
        val speed = stack.getDestroySpeed(state)
        if (speed <= 1f || !efficiency) return speed
        val level = stack.enchantments.entrySet().firstOrNull { it.key.`is`(Enchantments.EFFICIENCY) }?.intValue ?: 0
        return if (level > 0) speed + level * level + 1 else speed
    }

    // Same as in Player.getDestroySpeed.
    private fun playerSpeed(self: LocalPlayer, onGround: Boolean): Float {
        var speed = self.getAttributeValue(Attributes.BLOCK_BREAK_SPEED).toFloat()
        if (MobEffectUtil.hasDigSpeed(self)) speed *= 1f + (MobEffectUtil.getDigSpeedAmplification(self) + 1) * 0.2f
        self.getEffect(MobEffects.MINING_FATIGUE)?.let { speed *= 0.3f.pow(it.amplifier + 1) }
        if (self.isUnderWater) {
            speed *= self.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED).toFloat()
        }
        return if (onGround) speed else speed / 5f
    }
}
