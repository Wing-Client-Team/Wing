package dev.wings.client.shared

import net.minecraft.client.Minecraft
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.world.phys.AABB
import kotlin.math.roundToInt

// Draws boxes in the world. Call it while the level is being drawn, in every frame the box should be there.
object BoxRenderer {
    // The colors include their opacity, see color. A width of 1 looks the same as the game's own block outline.
    fun draw(box: AABB, fill: Int, outline: Int, width: Double, throughWalls: Boolean = true) {
        val gizmo = Gizmos.cuboid(box, GizmoStyle.strokeAndFill(outline, lineWidth(width), fill))
        if (throughWalls) gizmo.setAlwaysOnTop()
    }

    fun lineWidth(width: Double): Float = Minecraft.getInstance().window.appropriateLineWidth * width.toFloat()

    fun color(rgb: Int, opacityPercent: Double): Int {
        val alpha = (opacityPercent / 100.0 * 255.0).roundToInt().coerceIn(0, 255)
        return (alpha shl 24) or rgb
    }
}
