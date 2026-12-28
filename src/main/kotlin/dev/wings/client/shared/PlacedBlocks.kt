package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos

// Blocks we told the server to place, but can't see yet.
object PlacedBlocks {
    private const val LONGEST_WAIT = 250.0

    private val placed = HashSet<BlockPos>()
    private val waiting = HashMap<BlockPos, Timer>()

    init {
        Shared.onAfterSend { endTick() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            placed.clear()
            waiting.clear()
        }
    }

    // Placed since the last movement packet. The next block can already be placed against them.
    val new: Set<BlockPos>
        get() = placed

    fun isNew(pos: BlockPos): Boolean = pos in placed

    // Whether the server has yet to tell us what became of it.
    fun isWaiting(pos: BlockPos): Boolean {
        val self = Minecraft.getInstance().player ?: return false
        return waiting[pos]?.passed(LONGEST_WAIT + ServerState.ping(self)) == false
    }

    fun add(pos: BlockPos) {
        placed += pos
        waiting[pos] = Timer().also { it.restart() }
    }

    private fun endTick() {
        placed.clear()
        waiting.keys.removeIf { !isWaiting(it) }
    }

    // Called by the mixin.
    fun onBlockUpdate(pos: BlockPos) {
        waiting.remove(pos)
    }
}
