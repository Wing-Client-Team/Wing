package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.mixin.player.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos

// Lets Auto Crystal use a block that is about to break. Only does something if Mine Ignore is on.
object CrystalMining {
    private const val ALMOST_DONE = 0.9f

    // Set after swapping a crystal in while Speed Mine works, until its block is gone.
    var waitForBlock = false

    // Whether to act as if the block is already gone.
    fun isActive(): Boolean = when {
        !CrystalPlace.mineIgnore.value -> false
        SpeedMine.enabled -> SpeedMine.isAlmostDone() || SpeedMine.isBreaking()
        else -> minedByHand() != null
    }

    // The block that is about to break.
    fun almostMined(): BlockPos? = when {
        !isActive() -> null
        SpeedMine.enabled -> SpeedMine.target?.takeIf { SpeedMine.isMining() }
        else -> minedByHand()
    }

    // Whether crystals have to be swapped in without selecting another slot.
    fun needsInventorySwap(): Boolean = SpeedMine.enabled && SpeedMine.losesProgressOnSwitch && isActive()

    fun isWaitingForBlock(): Boolean {
        if (!isActive()) waitForBlock = false
        return waitForBlock
    }

    private fun minedByHand(): BlockPos? {
        val gameMode = Minecraft.getInstance().gameMode ?: return null
        if (!gameMode.isDestroying) return null
        val mining = gameMode as MultiPlayerGameModeAccessor
        return if (mining.`wing$destroyProgress`() >= ALMOST_DONE) mining.`wing$destroyBlockPos`() else null
    }
}
