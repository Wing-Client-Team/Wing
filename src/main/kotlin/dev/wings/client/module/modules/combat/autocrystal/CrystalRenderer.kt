package dev.wings.client.module.modules.combat

import com.mojang.blaze3d.vertex.PoseStack
import dev.wings.client.module.modules.render.BlockSelectionRenderer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes
import kotlin.math.roundToInt

// Draws the blocks crystals were placed on, and the predicted path.
object CrystalRenderer {
    private const val FULL_TIME = 150.0
    private const val HIDE_TICKS = 10

    private val boxes = LinkedHashMap<BlockPos, Long>()

    fun initialize() {
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            if (AutoCrystal.enabled) {
                render(context.poseStack(), context.submitNodeCollector(), context.levelState().cameraRenderState.pos)
            }
        }
    }

    fun reset() = boxes.clear()

    fun add(base: BlockPos) {
        if (!CrystalRender.enabled) return
        if (!CrystalRender.fade.value || !CrystalRender.multiFade.value) boxes.clear()
        boxes[base] = System.nanoTime()
    }

    // Called by the mixin. Crystals we just hit spin faster until they are hidden.
    fun isFading(crystal: EndCrystal): Boolean {
        return AutoCrystal.enabled && CrystalBreak.inhibit.value && crystal.id in CrystalState.hitIds &&
            crystal.tickCount < HIDE_TICKS
    }

    // Called by the mixin. By now the server has removed the crystals we hit.
    fun isHidden(crystal: EndCrystal, self: LocalPlayer): Boolean {
        return isFading(crystal) && crystal.tickCount * 50 >= maxOf(CrystalConnection.ping(self), 50)
    }

    private fun render(poses: PoseStack, collector: SubmitNodeCollector, camera: Vec3) {
        boxes.values.removeIf { opacity(it) <= 0.0 }
        for ((base, time) in boxes) {
            poses.pushPose()
            poses.translate(base.x - camera.x, base.y - camera.y, base.z - camera.z)
            renderBox(poses, collector, opacity(time))
            poses.popPose()
        }
        if (CrystalExtrapolation.enabled && CrystalExtrapolation.draw.value) renderPath(poses, collector, camera)
    }

    // 1 at first, then fading to 0.
    private fun opacity(time: Long): Double {
        val fading = (System.nanoTime() - time) / 1_000_000.0 - FULL_TIME
        if (fading <= 0.0) return 1.0
        return if (CrystalRender.fade.value) 1.0 - fading / (CrystalRender.fadeTime.value * 1000.0) else 0.0
    }

    private fun renderBox(poses: PoseStack, collector: SubmitNodeCollector, opacity: Double) {
        val fill = color(CrystalRender.fill.value, CrystalRender.fillOpacity.value * opacity)
        collector.submitCustomGeometry(poses, RenderTypes.debugFilledBox()) { pose, consumer ->
            BlockSelectionRenderer.addFilledBox(pose, consumer, AABB(BlockPos.ZERO), fill)
        }
        val outline = color(CrystalRender.outline.value, CrystalRender.outlineOpacity.value * opacity)
        collector.submitShapeOutline(poses, Shapes.block(), RenderTypes.linesTranslucent(), outline, lineWidth(), true)
    }

    private fun renderPath(poses: PoseStack, collector: SubmitNodeCollector, camera: Vec3) {
        val target = CrystalState.target ?: return
        val points = CrystalPrediction.path(target).take(CrystalPrediction.ticks(target)).map { it.bottomCenter.subtract(camera) }
        val color = color(CrystalRender.outline.value, CrystalRender.outlineOpacity.value)
        val width = lineWidth()
        collector.submitCustomGeometry(poses, RenderTypes.linesTranslucent()) { pose, consumer ->
            for ((from, to) in points.zipWithNext()) {
                val direction = to.subtract(from).normalize()
                for (point in listOf(from, to)) {
                    consumer.addVertex(pose, point.x.toFloat(), point.y.toFloat(), point.z.toFloat())
                        .setColor(color)
                        .setNormal(pose, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat())
                        .setLineWidth(width)
                }
            }
        }
    }

    private fun lineWidth(): Float {
        return Minecraft.getInstance().window.appropriateLineWidth * CrystalRender.lineWidth.value.toFloat()
    }

    private fun color(rgb: Int, opacityPercent: Double): Int {
        val alpha = (opacityPercent / 100.0 * 255.0).roundToInt().coerceIn(0, 255)
        return (alpha shl 24) or rgb
    }
}
