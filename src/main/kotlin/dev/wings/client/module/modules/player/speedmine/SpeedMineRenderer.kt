package dev.wings.client.module.modules.player

import dev.wings.client.shared.BoxRenderer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.roundToInt

// Draws the blocks we mine.
object SpeedMineRenderer {
    private const val FULL_TIME = 150.0
    private const val FADE_TIME = 600.0
    private const val BRIGHTNESS = 0.8
    private const val GREEN_FROM = 0.8

    // When we last saw the target.
    private var seen: Long? = null

    private class Frame(val level: ClientLevel, val self: LocalPlayer, val partialTick: Float)

    fun initialize() {
        LevelRenderEvents.COLLECT_SUBMITS.register {
            val minecraft = Minecraft.getInstance()
            val self = minecraft.player
            val level = minecraft.level
            if (SpeedMine.enabled && MineRenderGroup.enabled && self != null && level != null) {
                render(Frame(level, self, minecraft.deltaTracker.getGameTimeDeltaPartialTick(true)))
            }
        }
    }

    fun clear() {
        seen = null
    }

    private fun render(frame: Frame) {
        SpeedMineState.queue.forEach { renderQueued(frame, it) }
        val target = SpeedMineState.target
        val second = SpeedMineState.second
        if (SpeedMine.extraBreak.value && second != null && second.pos != target?.pos &&
            SpeedMineTools.canBreak(frame.level, frame.self, second.pos)
        ) {
            renderBlock(frame, second.pos, progress(frame, second), 1.0)
        }
        if (target == null) return
        val canBreak = SpeedMineTools.canBreak(frame.level, frame.self, target.pos)
        val stays = MineRebreakGroup.isInstant && (MineRenderGroup.air.value || MineRenderGroup.fade.value)
        if (canBreak) seen = System.nanoTime()
        if (!canBreak && !stays) return
        val opacity = if (canBreak || MineRenderGroup.air.value) 1.0 else fading()
        if (opacity > 0.0) renderBlock(frame, target.pos, progress(frame, target) / SpeedMine.damage.value, opacity)
    }

    private fun progress(frame: Frame, block: MinedBlock): Double {
        if (!block.progress.isFinite()) return 1.0
        return Mth.lerp(frame.partialTick, block.lastProgress, block.progress).toDouble()
    }

    private fun fading(): Double {
        val time = (System.nanoTime() - (seen ?: return 0.0)) / 1_000_000.0 - FULL_TIME
        return (1.0 - time.coerceAtLeast(0.0) / FADE_TIME).coerceIn(0.0, 1.0)
    }

    private fun renderBlock(frame: Frame, pos: BlockPos, rawProgress: Double, opacity: Double) {
        val progress = rawProgress.coerceIn(0.0, 1.0)
        val shape = frame.level.getBlockState(pos).getShape(frame.level, pos)
        val box = if (shape.isEmpty) AABB(BlockPos.ZERO) else resize(shape.bounds(), progress)
        val fill = color(MineRenderGroup.fill.value, progress, MineRenderGroup.fillOpacity.value * opacity)
        val outline = color(MineRenderGroup.outline.value, progress, MineRenderGroup.outlineOpacity.value * opacity)
        // Through walls, as the box can be inside the block.
        BoxRenderer.draw(box.move(pos), fill, outline, MineRenderGroup.lineWidth.value)
    }

    private fun renderQueued(frame: Frame, pos: BlockPos) {
        val shape = frame.level.getBlockState(pos).getShape(frame.level, pos)
        if (shape.isEmpty) return
        val outline = color(MineRenderGroup.outline.value, 0.0, MineRenderGroup.outlineOpacity.value)
        BoxRenderer.draw(shape.bounds().move(pos), 0, outline, MineRenderGroup.lineWidth.value)
    }

    private fun resize(box: AABB, progress: Double): AABB {
        val scale = when (MineRenderGroup.box.value) {
            MineBox.PLAIN -> 1.0
            MineBox.IN -> 1.0 - progress
            MineBox.OUT -> progress
        }
        val center = box.center
        val half = Vec3(box.xsize, box.ysize, box.zsize).scale(scale / 2.0)
        return AABB(center.subtract(half), center.add(half))
    }

    private fun color(custom: Int, progress: Double, opacityPercent: Double): Int {
        if (MineRenderGroup.color.value == MineColor.CUSTOM) return BoxRenderer.color(custom, opacityPercent)
        val done = ((progress - GREEN_FROM) / (1.0 - GREEN_FROM)).coerceAtLeast(0.0)
        val red = ((BRIGHTNESS - done).coerceAtLeast(0.0) * 255.0).roundToInt()
        val green = (BRIGHTNESS * done * 255.0).roundToInt()
        return BoxRenderer.color((red shl 16) or (green shl 8), opacityPercent)
    }
}
