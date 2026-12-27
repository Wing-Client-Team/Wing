package dev.wings.client.module.modules.combat

import com.mojang.blaze3d.vertex.PoseStack
import dev.wings.client.module.modules.render.BlockSelectionRenderer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes
import kotlin.math.roundToInt

// Draws a box around the target that fades in and out.
object AuraRenderer {
    private const val FADE_TIME = 250.0

    // The box stays on the last target while it fades out.
    private var shown: Entity? = null
    private var visible = false
    private var startOpacity = 0.0
    private var startTime = 0L

    fun initialize() {
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            if (Aura.enabled && AuraRender.enabled) {
                render(context.poseStack(), context.submitNodeCollector(), context.levelState().cameraRenderState.pos)
            }
        }
    }

    fun reset() {
        shown = null
        visible = false
        startOpacity = 0.0
        startTime = 0L
    }

    private fun render(poses: PoseStack, collector: SubmitNodeCollector, camera: Vec3) {
        val target = Aura.target
        if ((target != null) != visible) {
            startOpacity = opacity()
            startTime = System.nanoTime()
            visible = target != null
        }
        if (target != null) shown = target
        val entity = shown ?: return
        val opacity = opacity()
        if (opacity <= 0.0) {
            if (!visible) shown = null
            return
        }

        val partialTick = Minecraft.getInstance().deltaTracker.getGameTimeDeltaPartialTick(false).toDouble()
        val position = entity.oldPosition().lerp(entity.position(), partialTick).subtract(camera)
        val box = entity.boundingBox.move(entity.position().scale(-1.0))
        poses.pushPose()
        poses.translate(position.x, position.y, position.z)
        val fill = color(AuraRender.fill.value, AuraRender.fillOpacity.value * opacity)
        collector.submitCustomGeometry(poses, RenderTypes.debugFilledBox()) { pose, consumer ->
            BlockSelectionRenderer.addFilledBox(pose, consumer, box, fill)
        }
        val outline = color(AuraRender.outline.value, AuraRender.outlineOpacity.value * opacity)
        val width = Minecraft.getInstance().window.appropriateLineWidth * AuraRender.lineWidth.value.toFloat()
        collector.submitShapeOutline(poses, Shapes.create(box), RenderTypes.linesTranslucent(), outline, width, true)
        poses.popPose()
    }

    private fun opacity(): Double {
        val progress = ((System.nanoTime() - startTime) / 1_000_000.0 / FADE_TIME).coerceIn(0.0, 1.0)
        val goal = if (visible) 1.0 else 0.0
        return startOpacity + (goal - startOpacity) * progress
    }

    private fun color(rgb: Int, opacityPercent: Double): Int {
        val alpha = (opacityPercent / 100.0 * 255.0).roundToInt().coerceIn(0, 255)
        return (alpha shl 24) or rgb
    }
}
