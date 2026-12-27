package dev.wings.client.module.modules.combat

import dev.wings.mixin.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos

object CrystalMining {
    private const val ALMOST_DONE = 0.9f

    // The block that is about to break, if Mine Ignore is on.
    fun almostMined(): BlockPos? {
        val gameMode = Minecraft.getInstance().gameMode ?: return null
        if (!CrystalPlace.mineIgnore.value || !gameMode.isDestroying) return null
        val mining = gameMode as MultiPlayerGameModeAccessor
        return if (mining.`wing$destroyProgress`() >= ALMOST_DONE) mining.`wing$destroyBlockPos`() else null
    }
}
