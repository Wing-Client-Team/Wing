package dev.wings.client.module.modules.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.VoxelShape

// Renders the customized block outline and optional fill submitted by the
// LevelRenderer mixin. Kept in Kotlin so the callback is not an invokedynamic
// inside a mixin class.
object BlockSelectionRenderer {
    fun render(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        levelRenderState: LevelRenderState,
        state: BlockOutlineRenderState
    ) {
        val cameraPos = levelRenderState.cameraRenderState.pos
        val blockPos = state.pos()

        poseStack.pushPose()
        try {
            poseStack.translate(
                blockPos.x - cameraPos.x,
                blockPos.y - cameraPos.y,
                blockPos.z - cameraPos.z
            )

            submitOutline(poseStack, collector, state)
            if (BlockSelection.fill.value) {
                submitFill(poseStack, collector, state.shape)
            }
        } finally {
            poseStack.popPose()
        }
    }

    private fun submitOutline(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        state: BlockOutlineRenderState
    ) {
        val color = BlockSelection.outlineArgb()
        if ((color ushr 24) == 0) {
            return
        }

        val minecraft = Minecraft.getInstance()
        val lineWidth = BlockSelection.outlineWidth(minecraft.window.appropriateLineWidth)
        val renderType = if (minecraft.gameRenderer.useImprovedTransparency()) {
            RenderTypes.linesTranslucentNoDepthWrite()
        } else {
            RenderTypes.linesTranslucent()
        }

        collector.submitShapeOutline(
            poseStack,
            state.shape,
            renderType,
            color,
            lineWidth,
            state.isTranslucent
        )
    }

    private fun submitFill(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        shape: VoxelShape
    ) {
        val color = BlockSelection.fillArgb()
        if ((color ushr 24) == 0) {
            return
        }

        val boxes = shape.toAabbs()
        if (boxes.isEmpty()) {
            return
        }

        collector.submitCustomGeometry(poseStack, RenderTypes.debugFilledBox()) { pose, consumer ->
            boxes.forEach { box ->
                addFilledBox(pose, consumer, box, color)
            }
        }
    }

    private fun addFilledBox(
        pose: PoseStack.Pose,
        consumer: VertexConsumer,
        box: AABB,
        color: Int
    ) {
        val minX = box.minX.toFloat()
        val minY = box.minY.toFloat()
        val minZ = box.minZ.toFloat()
        val maxX = box.maxX.toFloat()
        val maxY = box.maxY.toFloat()
        val maxZ = box.maxZ.toFloat()

        addQuad(
            pose, consumer, color,
            minX, minY, minZ,
            maxX, minY, minZ,
            maxX, minY, maxZ,
            minX, minY, maxZ
        )
        addQuad(
            pose, consumer, color,
            minX, maxY, maxZ,
            maxX, maxY, maxZ,
            maxX, maxY, minZ,
            minX, maxY, minZ
        )
        addQuad(
            pose, consumer, color,
            maxX, minY, minZ,
            minX, minY, minZ,
            minX, maxY, minZ,
            maxX, maxY, minZ
        )
        addQuad(
            pose, consumer, color,
            minX, minY, maxZ,
            maxX, minY, maxZ,
            maxX, maxY, maxZ,
            minX, maxY, maxZ
        )
        addQuad(
            pose, consumer, color,
            minX, minY, minZ,
            minX, minY, maxZ,
            minX, maxY, maxZ,
            minX, maxY, minZ
        )
        addQuad(
            pose, consumer, color,
            maxX, minY, maxZ,
            maxX, minY, minZ,
            maxX, maxY, minZ,
            maxX, maxY, maxZ
        )
    }

    private fun addQuad(
        pose: PoseStack.Pose,
        consumer: VertexConsumer,
        color: Int,
        x1: Float,
        y1: Float,
        z1: Float,
        x2: Float,
        y2: Float,
        z2: Float,
        x3: Float,
        y3: Float,
        z3: Float,
        x4: Float,
        y4: Float,
        z4: Float
    ) {
        consumer.addVertex(pose, x1, y1, z1).setColor(color)
        consumer.addVertex(pose, x2, y2, z2).setColor(color)
        consumer.addVertex(pose, x3, y3, z3).setColor(color)
        consumer.addVertex(pose, x4, y4, z4).setColor(color)
    }
}
