package dev.wings.client.module.modules.player

import dev.wings.client.shared.ServerState
import dev.wings.client.shared.Timer
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import kotlin.math.ceil

// Notices when the server didn't break a block we told it to break.
object SpeedMineReply {
    private const val MIN_WAIT = 750.0
    private const val PINGS = 15
    private const val TICK = 50.0

    // Drops fall and move away soon.
    private const val DROP_RANGE = 0.5
    private const val DROP_AGE = 10

    private val timer = Timer()
    private var waiting: BlockPos? = null
    private var tool: Item? = null
    private var wear = 0

    // Call this while the tool is in our hand.
    fun start(self: LocalPlayer, pos: BlockPos) {
        if (waiting != null) return
        waiting = pos
        tool = self.mainHandItem.item
        wear = toolWear(self)
        timer.restart()
    }

    fun clear() {
        waiting = null
    }

    // Called by the mixin.
    fun onBlockUpdate(pos: BlockPos, state: BlockState) {
        SpeedMineBreaker.onBlockUpdate(pos)
        if (!state.isAir) return
        if (pos == waiting) clear()
        SpeedMineState.target?.let { if (it.pos == pos) it.wasBroken = true }
        // Whoever places a shulker box here next, it may not be ours.
        SpeedMineState.ownShulkers.remove(pos)
    }

    fun isOverdue(level: ClientLevel, self: LocalPlayer): Boolean {
        val pos = waiting ?: return false
        if (pos != SpeedMineState.target?.pos || !SpeedMineTools.canBreak(level, self, pos)) {
            clear()
            return false
        }
        if (toolWear(self) > wear) {
            confirm()
            return false
        }
        if (!MineRebreakGroup.isInstant || MineSwapGroup.mode.value == MineSwap.NONE) return false
        val wait = waitTime(self)
        if (!timer.passed(wait)) return false
        if (!hasFreshDrops(level, pos)) return true
        confirm()
        return false
    }

    // If a block is broken and placed again within a tick, the server never tells us that it was gone. But breaking it
    // wears down the tool and drops items, which doesn't happen when the server refuses.
    private fun confirm() {
        SpeedMineState.target?.wasBroken = true
        clear()
    }

    private fun toolWear(self: LocalPlayer): Int {
        return (0 until Inventory.INVENTORY_SIZE).map { self.inventory.getItem(it) }
            .filter { it.item === tool }.sumOf { it.damageValue }
    }

    private fun hasFreshDrops(level: ClientLevel, pos: BlockPos): Boolean {
        return level.getEntitiesOfClass(ItemEntity::class.java, AABB(pos).inflate(DROP_RANGE))
            .any { it.tickCount <= DROP_AGE }
    }

    private fun waitTime(self: LocalPlayer): Double {
        val wait = maxOf(ceil(ServerState.ping(self) * PINGS / TICK) * TICK, MIN_WAIT)
        val scaled = if (SpeedMine.tpsSync.value) ServerState.scaled(wait) else wait
        // The setting is in seconds.
        return scaled + MineRebreakGroup.instantDelay.value * 1000.0
    }
}
