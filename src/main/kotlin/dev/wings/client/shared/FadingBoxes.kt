package dev.wings.client.shared

import com.mojang.blaze3d.vertex.PoseStack
import dev.wings.client.module.modules.render.BlockSelectionRenderer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes

// How boxes look right now. The colors include their opacity, see BoxRenderer.color.
class BoxStyle(val fill: (opacity: Double) -> Int, val outline: (opacity: Double) -> Int, val width: Double)

// Marks blocks for a moment. Give every module its own.
// The time to fade is in milliseconds, or 0 to disappear at once.
class FadingBoxes(private val style: () -> BoxStyle, private val fadeTime: () -> Double) {
    companion object {
        private const val FULL_TIME = 150.0
    }

    private val boxes = LinkedHashMap<BlockPos, Long>()

    init {
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            render(context.poseStack(), context.submitNodeCollector(), context.levelState().cameraRenderState.pos)
        }
    }

    // Starts over if it is already there.
    fun add(pos: BlockPos) {
        boxes[pos.immutable()] = System.nanoTime()
    }

    fun clear() = boxes.clear()

    private fun render(poses: PoseStack, collector: SubmitNodeCollector, camera: Vec3) {
        boxes.values.removeIf { opacity(it) <= 0.0 }
        if (boxes.isEmpty()) return
        val style = style()
        for ((pos, time) in boxes) {
            poses.pushPose()
            poses.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z)
            renderBox(poses, collector, style, opacity(time))
            poses.popPose()
        }
    }

    // 1 at first, then fading to 0.
    private fun opacity(time: Long): Double {
        val fading = (System.nanoTime() - time) / 1_000_000.0 - FULL_TIME
        if (fading <= 0.0) return 1.0
        val length = fadeTime()
        return if (length > 0.0) 1.0 - fading / length else 0.0
    }

    private fun renderBox(poses: PoseStack, collector: SubmitNodeCollector, style: BoxStyle, opacity: Double) {
        val fill = style.fill(opacity)
        collector.submitCustomGeometry(poses, RenderTypes.debugFilledBox()) { pose, consumer ->
            BlockSelectionRenderer.addFilledBox(pose, consumer, AABB(BlockPos.ZERO), fill)
        }
        val width = BoxRenderer.lineWidth(style.width)
        val outline = style.outline(opacity)
        collector.submitShapeOutline(poses, Shapes.block(), RenderTypes.linesTranslucent(), outline, width, true)
    }
}
