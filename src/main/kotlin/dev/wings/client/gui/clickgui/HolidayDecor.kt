package dev.wings.client.gui.clickgui

import dev.wings.client.gui.editor.settings.UiEditorSettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.util.Random
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// Seasonal ClickGUI overlay: snowfall, snow drifts, Christmas lights, snowy caps,
// candy-cane accents, and a small decorated tree.
object HolidayDecor {
    private const val SNOW_COLOR = 0xF2F8FF
    private const val SNOW_DRIFT_COLOR = 0xEAF3FF
    private const val CANDY_RED = 0xE0434E
    private const val CANDY_CREAM = 0xF7F2E7
    private const val WIRE_COLOR = 0x0B1F16
    private const val TREE_GREEN = 0x1E7A46
    private const val TREE_GREEN_LIGHT = 0x2B9558
    private const val TRUNK_COLOR = 0x5C3A21

    private val lightColors = intArrayOf(0xE84A5F, 0x57C785, 0xFFD166, 0x5DA9E9, 0xE58CDE)

    private const val FAR_FLAKE_COUNT = 80
    private const val NEAR_FLAKE_COUNT = 24

    private data class Flake(
        val x: Double,
        val y: Double,
        val fallSpeed: Double,
        val driftSpeed: Double,
        val swayAmount: Double,
        val swaySpeed: Double,
        val phase: Double,
        val size: Int,
        val alpha: Int,
        val twinkleSpeed: Double
    )

    private val farFlakes = generateFlakes(seed = 0x5A0F1A, count = FAR_FLAKE_COUNT, near = false)
    private val nearFlakes = generateFlakes(seed = 0xC0FFEE, count = NEAR_FLAKE_COUNT, near = true)

    fun renderBackdrop(
        graphics: GuiGraphicsExtractor,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        time: Double
    ) {
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) {
            return
        }

        if (UiEditorSettings.festiveDecorations.value) {
            renderLights(graphics, left, top, right, time)
            if (width >= 160 && height >= 120) {
                renderTree(graphics, right, bottom, time)
            }
        }

        if (UiEditorSettings.snowfall.value) {
            val area = width.toLong() * height.toLong()
            val farCount = (area / 5000L).toInt().coerceIn(14, farFlakes.size)
            renderSnowLayer(graphics, left, top, right, bottom, time, farFlakes, farCount)
            renderSnowdrift(graphics, left, top, right, bottom, time)
        }
    }

    fun renderForeground(
        graphics: GuiGraphicsExtractor,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        time: Double
    ) {
        if (!UiEditorSettings.snowfall.value) {
            return
        }

        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) {
            return
        }

        val area = width.toLong() * height.toLong()
        val nearCount = (area / 20000L).toInt().coerceIn(4, nearFlakes.size)
        renderSnowLayer(graphics, left, top, right, bottom, time, nearFlakes, nearCount)
    }

    fun renderSnowCap(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        width: Int,
        seed: Int
    ) {
        if (!UiEditorSettings.snowfall.value || width <= 2) {
            return
        }

        val left = x + 1
        val right = x + width - 1
        if (right <= left) {
            return
        }

        val highlight = ClickGuiTheme.withAlpha(0xFFFFFF, 0xE8)
        val shade = ClickGuiTheme.withAlpha(SNOW_DRIFT_COLOR, 0xC4)
        graphics.fill(left, y, right, y + 1, highlight)
        graphics.fill(left, y + 1, right, y + 2, shade)

        var cursor = left + 2
        var state = seed * 0x9E3779B9.toInt() + 0x7F4A7C15
        while (cursor < right - 2) {
            state = state * 1664525 + 1013904223
            val bits = state ushr 8
            val dripWidth = 2 + (bits and 1)
            val dripRight = minOf(cursor + dripWidth, right)
            if (dripRight > cursor) {
                graphics.fill(cursor, y + 2, dripRight, y + 3, shade)
            }
            cursor += 6 + ((bits ushr 4) and 7)
        }
    }

    fun renderCandyLine(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        if (width <= 0 || height <= 0) {
            return
        }

        val red = ClickGuiTheme.opaque(CANDY_RED)
        val cream = ClickGuiTheme.opaque(CANDY_CREAM)
        val stripe = 3
        var px = x
        var index = 0
        while (px < x + width) {
            val end = minOf(px + stripe, x + width)
            graphics.fill(px, y, end, y + height, if (index % 2 == 0) red else cream)
            px = end
            index++
        }
    }

    private fun renderLights(
        graphics: GuiGraphicsExtractor,
        left: Int,
        top: Int,
        right: Int,
        time: Double
    ) {
        if (right - left < 64) {
            return
        }

        val anchorSpacing = 78
        val sagDepth = 5.0
        val wire = ClickGuiTheme.withAlpha(WIRE_COLOR, 0xB0)

        var wireX = left
        while (wireX < right) {
            val span = ((wireX - left) % anchorSpacing) / anchorSpacing.toDouble()
            val sag = (sin(span * PI) * sagDepth).roundToInt()
            val wireY = top + 1 + sag
            graphics.fill(wireX, wireY, minOf(wireX + 6, right), wireY + 1, wire)
            wireX += 6
        }

        val spacing = 26
        var index = 0
        var bulbX = left + spacing / 2
        while (bulbX + 4 < right) {
            val span = ((bulbX - left) % anchorSpacing) / anchorSpacing.toDouble()
            val sag = (sin(span * PI) * sagDepth).roundToInt()
            val bulbY = top + 1 + sag + 1
            val color = lightColors[index % lightColors.size]
            val twinkle = 0.68 + 0.32 * sin(time * 2.6 + index * 1.37)
            val coreAlpha = (255 * twinkle).toInt().coerceIn(100, 255)
            val glowAlpha = (78 * twinkle).toInt().coerceIn(16, 108)
            val glow = ClickGuiTheme.withAlpha(color, glowAlpha)

            graphics.fill(bulbX - 3, bulbY, bulbX + 6, bulbY + 4, glow)
            graphics.fill(bulbX - 1, bulbY - 2, bulbX + 4, bulbY + 6, glow)
            graphics.fill(
                bulbX,
                bulbY,
                bulbX + 3,
                bulbY + 4,
                ClickGuiTheme.withAlpha(color, coreAlpha)
            )
            graphics.fill(
                bulbX,
                bulbY + 1,
                bulbX + 1,
                bulbY + 3,
                ClickGuiTheme.withAlpha(0xFFFFFF, (coreAlpha * 0.55).toInt())
            )
            graphics.fill(bulbX + 1, bulbY - 1, bulbX + 2, bulbY, ClickGuiTheme.withAlpha(WIRE_COLOR, 0xE0))
            index++
            bulbX += spacing
        }
    }

    private fun renderTree(
        graphics: GuiGraphicsExtractor,
        right: Int,
        bottom: Int,
        time: Double
    ) {
        val baseX = right - 28
        val baseY = bottom - 2

        graphics.fill(baseX - 1, baseY - 6, baseX + 2, baseY, ClickGuiTheme.withAlpha(TRUNK_COLOR, 0xD8))

        val tiers = arrayOf(
            intArrayOf(-36, -22, 7),
            intArrayOf(-27, -11, 11),
            intArrayOf(-16, 1, 15)
        )
        tiers.forEachIndexed { tierIndex, tier ->
            val tipY = baseY + tier[0]
            val endY = baseY + tier[1]
            val halfWidth = tier[2]
            val rows = (endY - tipY).coerceAtLeast(1)
            val color = ClickGuiTheme.withAlpha(
                if (tierIndex % 2 == 0) TREE_GREEN else TREE_GREEN_LIGHT,
                0xE6
            )
            for (row in 0 until rows) {
                val half = ((row + 1).toDouble() / rows * halfWidth)
                    .roundToInt().coerceAtLeast(1)
                val rowY = tipY + row
                graphics.fill(baseX - half, rowY, baseX + half + 1, rowY + 1, color)
            }
        }

        val ornaments = arrayOf(
            intArrayOf(-3, -30, 0xE84A5F),
            intArrayOf(2, -25, 0xFFD166),
            intArrayOf(-6, -17, 0xF4F7FF),
            intArrayOf(4, -20, 0xE84A5F),
            intArrayOf(0, -13, 0x5DA9E9),
            intArrayOf(-8, -5, 0xFFD166),
            intArrayOf(7, -7, 0xE84A5F),
            intArrayOf(3, -1, 0xF4F7FF)
        )
        ornaments.forEachIndexed { index, ornament ->
            val twinkle = 0.75 + 0.25 * sin(time * 3.1 + index * 1.13)
            val alpha = (255 * twinkle).toInt().coerceIn(120, 255)
            val ox = baseX + ornament[0]
            val oy = baseY + ornament[1]
            graphics.fill(ox, oy, ox + 2, oy + 2, ClickGuiTheme.withAlpha(ornament[2], alpha))
        }

        val starPulse = (0.72 + 0.28 * sin(time * 2.4)).coerceIn(0.0, 1.0)
        val starAlpha = (255 * starPulse).toInt()
        val starColor = ClickGuiTheme.withAlpha(0xFFD75E, starAlpha)
        val starCore = ClickGuiTheme.withAlpha(0xFFF3B0, starAlpha)
        graphics.fill(baseX - 1, baseY - 39, baseX + 2, baseY - 36, starColor)
        graphics.fill(baseX - 2, baseY - 38, baseX + 3, baseY - 37, starCore)
        graphics.fill(baseX, baseY - 40, baseX + 1, baseY - 35, starColor)
    }

    private fun renderSnowdrift(
        graphics: GuiGraphicsExtractor,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        time: Double
    ) {
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) {
            return
        }

        val step = 6
        val maxDepth = (height * 0.055).coerceIn(4.0, 14.0)
        for (layer in 0..1) {
            val alpha = if (layer == 0) 0x24 else 0x3E
            val crestAlpha = if (layer == 0) 0x40 else 0x66
            val fill = ClickGuiTheme.withAlpha(SNOW_DRIFT_COLOR, alpha)
            val crest = ClickGuiTheme.withAlpha(0xFFFFFF, crestAlpha)
            val layerDepth = maxDepth * if (layer == 0) 1.0 else 0.62
            val phase = time * (if (layer == 0) 0.18 else 0.12)
            val primaryFreq = if (layer == 0) 2.2 else 3.4
            val secondaryFreq = if (layer == 0) 5.6 else 8.1

            var x = left
            while (x < right) {
                val end = minOf(x + step, right)
                val rel = (x - left).toDouble() / width
                val primary = sin(rel * PI * primaryFreq + phase) * 0.5 + 0.5
                val secondary = sin(rel * PI * secondaryFreq - phase * 1.4 + layer) * 0.5 + 0.5
                val depth = ((primary * 0.7 + secondary * 0.3) * layerDepth + 2.0)
                val driftTop = (bottom - depth.roundToInt()).coerceIn(top, bottom)
                graphics.fill(x, driftTop, end, bottom, fill)
                if (layer == 1) {
                    graphics.fill(x, driftTop, end, driftTop + 1, crest)
                }
                x += step
            }
        }
    }

    private fun renderSnowLayer(
        graphics: GuiGraphicsExtractor,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        time: Double,
        flakes: List<Flake>,
        count: Int
    ) {
        val width = right - left
        val height = bottom - top
        val limit = minOf(count, flakes.size)
        for (index in 0 until limit) {
            val flake = flakes[index]
            val yNorm = floorMod(flake.y + time * flake.fallSpeed, 1.0)
            val xNorm = floorMod(
                flake.x + time * flake.driftSpeed +
                    sin(time * flake.swaySpeed + flake.phase) * flake.swayAmount,
                1.0
            )
            val edgeDistance = minOf(yNorm, 1.0 - yNorm)
            val fade = (edgeDistance / 0.045).coerceIn(0.0, 1.0)
            val twinkle = 0.72 + 0.28 * sin(time * flake.twinkleSpeed + flake.phase * 1.7)
            val alpha = (flake.alpha * fade * twinkle).toInt()
            if (alpha < 8) {
                continue
            }

            val cx = left + (xNorm * width).roundToInt()
            val cy = top + (yNorm * height).roundToInt()
            drawFlake(graphics, cx, cy, flake.size, ClickGuiTheme.withAlpha(SNOW_COLOR, alpha))
        }
    }

    private fun drawFlake(
        graphics: GuiGraphicsExtractor,
        cx: Int,
        cy: Int,
        size: Int,
        color: Int
    ) {
        when (size) {
            1 -> graphics.fill(cx, cy, cx + 1, cy + 1, color)

            2 -> {
                graphics.fill(cx - 1, cy, cx + 2, cy + 1, color)
                graphics.fill(cx, cy - 1, cx + 1, cy + 2, color)
            }

            else -> {
                graphics.fill(cx - 2, cy, cx + 3, cy + 1, color)
                graphics.fill(cx, cy - 2, cx + 1, cy + 3, color)
                graphics.fill(cx - 2, cy - 2, cx - 1, cy - 1, color)
                graphics.fill(cx + 2, cy - 2, cx + 3, cy - 1, color)
                graphics.fill(cx - 2, cy + 2, cx - 1, cy + 3, color)
                graphics.fill(cx + 2, cy + 2, cx + 3, cy + 3, color)
            }
        }
    }

    private fun generateFlakes(seed: Int, count: Int, near: Boolean): List<Flake> {
        val random = Random(seed.toLong())
        return List(count) {
            val roll = random.nextDouble()
            val smallCutoff = if (near) 0.30 else 0.42
            val mediumCutoff = if (near) 0.80 else 0.86
            val size = when {
                roll < smallCutoff -> 1
                roll < mediumCutoff -> 2
                else -> 3
            }
            Flake(
                x = random.nextDouble(),
                y = random.nextDouble(),
                fallSpeed = if (near) {
                    0.10 + random.nextDouble() * 0.08
                } else {
                    0.028 + random.nextDouble() * 0.04
                },
                driftSpeed = (if (near) 0.024 else 0.011) * (0.5 + random.nextDouble()),
                swayAmount = if (near) {
                    0.012 + random.nextDouble() * 0.02
                } else {
                    0.005 + random.nextDouble() * 0.012
                },
                swaySpeed = 0.6 + random.nextDouble() * 1.5,
                phase = random.nextDouble() * PI * 2.0,
                size = size,
                alpha = if (near) {
                    0x48 + random.nextInt(0x40)
                } else {
                    0x90 + random.nextInt(0x55)
                },
                twinkleSpeed = 0.8 + random.nextDouble() * 2.2
            )
        }
    }

    private fun floorMod(value: Double, mod: Double): Double {
        val result = value % mod
        return if (result < 0.0) result + mod else result
    }
}
