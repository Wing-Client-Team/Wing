package dev.wings.client.gui.components

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.textures.FilterMode
import net.minecraft.client.renderer.texture.TextureResources
import java.util.function.Supplier
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Builds the hue/saturation wheel and selection ring once and uploads them to
// the GPU for the ClickGUI color palette.
internal object ColorWheelTextures {
    private const val WHEEL_RESOLUTION = 128
    private const val MARKER_RESOLUTION = 16
    private const val TAU = 6.2831855f

    private var wheelHandle: TextureResources? = null
    private var markerHandle: TextureResources? = null

    fun wheel(): TextureResources {
        wheelHandle?.let { return it }
        val image = NativeImage(WHEEL_RESOLUTION, WHEEL_RESOLUTION, false)
        try {
            generateWheel(image)
            return upload("Wing color wheel", image).also { wheelHandle = it }
        } finally {
            image.close()
        }
    }

    fun marker(): TextureResources {
        markerHandle?.let { return it }
        val image = NativeImage(MARKER_RESOLUTION, MARKER_RESOLUTION, false)
        try {
            generateMarker(image)
            return upload("Wing color marker", image).also { markerHandle = it }
        } finally {
            image.close()
        }
    }

    private fun upload(label: String, image: NativeImage): TextureResources {
        val sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        return TextureResources.from2dImage(Supplier { label }, image, sampler)
    }

    private fun generateWheel(image: NativeImage) {
        val resolution = WHEEL_RESOLUTION
        val half = resolution / 2.0
        for (y in 0 until resolution) {
            val ny = ((y + 0.5) / half) - 1.0
            for (x in 0 until resolution) {
                val nx = ((x + 0.5) / half) - 1.0
                val distance = sqrt(nx * nx + ny * ny)
                val angle = atan2(nx, -ny)
                val hue = (((angle / TAU) + 1.0) % 1.0).toFloat()
                val saturation = min(distance, 1.0).toFloat()
                val rgb = ColorMath.hsvToRgb(hue, saturation, 1f)

                if (distance <= 1.0) {
                    val coverage = ((1.0 - distance) * half + 0.5).coerceIn(0.0, 1.0)
                    val alpha = (coverage * 255.0).roundToInt().coerceIn(0, 255)
                    image.setPixel(x, y, (alpha shl 24) or rgb)
                } else {
                    // Keep the boundary color in transparent pixels so linear
                    // filtering does not create a dark halo around the wheel.
                    image.setPixel(x, y, rgb)
                }
            }
        }
    }

    private fun generateMarker(image: NativeImage) {
        val resolution = MARKER_RESOLUTION
        val half = resolution / 2.0
        for (y in 0 until resolution) {
            val ny = ((y + 0.5) / half) - 1.0
            for (x in 0 until resolution) {
                val nx = ((x + 0.5) / half) - 1.0
                val distance = sqrt(nx * nx + ny * ny).toFloat()
                val color = when {
                    distance in 0.46f..0.84f -> 0xFFFFFFFF.toInt()
                    distance in 0.36f..0.94f -> 0xFF000000.toInt()
                    else -> 0x00FFFFFF
                }
                image.setPixel(x, y, color)
            }
        }
    }
}
