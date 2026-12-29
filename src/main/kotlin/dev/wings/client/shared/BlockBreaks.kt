package dev.wings.client.shared

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.core.BlockPos

// Watches which blocks get broken, and how far other players are with the ones they mine.
object BlockBreaks {
    private const val NANOS = 1_000_000.0
    private const val STAGES = 10.0
    private const val IN_A_ROW = 1000.0
    private const val LONGEST_TIME = 30000.0

    // The server only tells us about every tenth.
    private class Mining(val pos: BlockPos, val firstStage: Int, var stage: Int) {
        val start = System.nanoTime()
        var lastChange = start

        // Between 0 and 1, but goes on after that.
        fun progress(ahead: Double): Double {
            val time = since(start) - since(lastChange)
            val perMillisecond = if (time > 0.0) (stage - firstStage) / STAGES / time else 0.0
            return stage / STAGES + perMillisecond * (since(lastChange) + ahead)
        }

        // Negative if it isn't done yet.
        fun timeSinceDone(ahead: Double): Double {
            val time = since(start) - since(lastChange)
            if (stage <= firstStage || time <= 0.0) return if (progress(ahead) >= 1.0) since(lastChange) else -1.0
            return (progress(ahead) - 1.0) * STAGES * time / (stage - firstStage)
        }
    }

    private class Breaks(var last: Long, var inARow: Int)

    private val mining = HashMap<Int, Mining>()
    private val broken = HashMap<BlockPos, Breaks>()

    init {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            mining.clear()
            broken.clear()
        }
    }

    // Whether a player is that far with it, some milliseconds from now, and didn't stop too long ago.
    fun isMined(pos: BlockPos, progress: Double, ahead: Double, longest: Double): Boolean = mining.values.any {
        it.pos == pos && it.progress(ahead) >= progress && it.timeSinceDone(ahead) < longest &&
            since(it.lastChange) < LONGEST_TIME
    }

    // Whether it was broken that often in a row, the last time a moment ago.
    fun isBrokenOften(pos: BlockPos, times: Int, longest: Double): Boolean {
        val breaks = broken[pos] ?: return false
        return breaks.inARow >= times && since(breaks.last) < longest
    }

    // Called by the mixin. Our own mining doesn't show up here.
    fun onProgress(id: Int, pos: BlockPos, stage: Int) {
        if (stage !in 0 until STAGES.toInt()) {
            mining.remove(id)
            return
        }
        val known = mining[id]
        if (known == null || known.pos != pos || stage < known.stage) {
            mining[id] = Mining(pos.immutable(), stage, stage)
        } else if (stage > known.stage) {
            known.stage = stage
            known.lastChange = System.nanoTime()
        }
    }

    // Called by the mixin.
    fun onBroken(pos: BlockPos) {
        mining.values.removeIf { it.pos == pos }
        broken.values.removeIf { since(it.last) > LONGEST_TIME }
        val breaks = broken.getOrPut(pos.immutable()) { Breaks(System.nanoTime(), 0) }
        breaks.inARow = if (since(breaks.last) < IN_A_ROW) breaks.inARow + 1 else 1
        breaks.last = System.nanoTime()
    }

    private fun since(time: Long): Double = (System.nanoTime() - time) / NANOS
}
