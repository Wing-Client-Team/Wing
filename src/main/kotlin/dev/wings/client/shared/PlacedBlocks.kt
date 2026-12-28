package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB

// Blocks we told the server to place, but can't see yet.
object PlacedBlocks {
    private const val LONGEST_WAIT = 250.0

    private val placed = HashSet<BlockPos>()
    private val unsent = HashSet<BlockPos>()
    private val waiting = HashMap<BlockPos, Timer>()

    init {
        Shared.onAfterSend { endTick() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            placed.clear()
            unsent.clear()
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

    // Whether a block will be placed there later in this tick. An entity that gets there first would stop it.
    fun isComing(box: AABB): Boolean = unsent.any { box.intersects(it) }

    // Unsent: it only goes out after the next movement packet.
    fun add(pos: BlockPos, isUnsent: Boolean = false) {
        placed += pos
        if (isUnsent) unsent += pos
        waiting[pos] = Timer().also { it.restart() }
    }

    private fun endTick() {
        placed.clear()
        unsent.clear()
        waiting.keys.removeIf { !isWaiting(it) }
    }

    // Called by the mixin.
    fun onBlockUpdate(pos: BlockPos) {
        waiting.remove(pos)
    }
}
