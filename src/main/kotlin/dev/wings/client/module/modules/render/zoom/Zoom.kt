package dev.wings.client.module.modules.render

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.NumberSetting
import kotlin.math.abs
import kotlin.math.exp

object Zoom : Module(
    name = "Zoom",
    description = "Zooms when enabled.",
    category = ModuleTags.RENDER
) {
    val zoomFactor = setting(
        NumberSetting(
            name = "Zoom factor",
            defaultValue = 1.5,
            minimum = 1.1,
            maximum = 100.0,
            step = 0.1,
            suffix = "x",
            description = "The zoom intensity used when Zoom is enabled.",
            logarithmic = true
        )
    )

    val scrollAdjust = subModule(ScrollAdjust)
    val smooth = subModule(Smooth)

    private var lastFrameNanos = 0L
    private var smoothedFactor = 1.0f
    private var scrolledFactor = zoomFactor.value.toFloat()

    init {
        zoomFactor.onChange {
            scrolledFactor = zoomFactor.value.toFloat()
        }
    }

    override fun onEnable() {
        lastFrameNanos = 0L
        scrolledFactor = zoomFactor.value.toFloat()
    }

    override fun onDisable() {
        lastFrameNanos = 0L
        // When you scroll to zoom and disabled the module,
        // reset to the manually configured factor
        scrolledFactor = zoomFactor.value.toFloat()
    }

    // Advances the smoothing state. Should be called once per frame before the
    // value is read; currentZoomFactor() itself stays free of side effects.
    fun updateSmoothing() {
        val target = if (enabled) scrolledFactor else 1.0f
        if (!smooth.enabled) {
            smoothedFactor = target
            lastFrameNanos = 0L
            return
        }

        val now = System.nanoTime()
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now
        }
        val elapsed = ((now - lastFrameNanos) / 1_000_000_000.0)
            .coerceIn(0.0, 0.1)
        lastFrameNanos = now

        val alpha = (1.0 - exp(-smooth.smoothSpeed.speed.value * elapsed)).toFloat()
        smoothedFactor += (target - smoothedFactor) * alpha
        if (abs(target - smoothedFactor) < 0.001f) {
            smoothedFactor = target
        }
    }

    // Returns the smoothed multiplier applied to the camera FOV. When the module
    // is off the factor eases back to 1, so disabling zoom is animated too.
    fun currentZoomFactor(): Float = smoothedFactor

    // Sensitivity is relative to the zoom factor.
    // Zoom in lower sensitivity, zoom out for higher
    fun sensitivityMultiplier(): Double {
        val factor = currentZoomFactor()
        return if (factor > 1.0f) 1.0 / factor.toDouble() else 1.0
    }

    fun handleScroll(vertical: Double): Boolean {
        if (!enabled || !scrollAdjust.enabled || vertical == 0.0) {
            return false
        }

        val step = scrollAdjust.scrollStep.step.value
        scrolledFactor = (scrolledFactor + (vertical * step).toFloat())
            .coerceIn(zoomFactor.minimum.toFloat(), zoomFactor.maximum.toFloat())
        return true
    }
}

object ScrollAdjust : Module(
    name = "Scroll Adjust",
    description = "Change the zoom intensity with the mouse wheel while zoomed.",
    showKeybind = false
) {
    val scrollStep = subModule(ScrollStep)

    init {
        setEnabled(true)
    }
}

object ScrollStep : Module(
    name = "Scroll Step",
    description = "How much each scroll changes the zoom intensity.",
    toggleable = false,
    showKeybind = false
) {
    val step = setting(
        NumberSetting(
            name = "Step",
            defaultValue = 0.5,
            minimum = 0.1,
            maximum = 2.0,
            step = 0.1,
            description = "How much each scroll changes the zoom intensity."
        )
    )
}

object Smooth : Module(
    name = "Smooth",
    description = "Ease the zoom in and out instead of snapping.",
    showKeybind = false
) {
    val smoothSpeed = subModule(SmoothSpeed)

    init {
        setEnabled(true)
    }
}

object SmoothSpeed : Module(
    name = "Smooth Speed",
    description = "How fast should the smooth transition go, higher = faster",
    toggleable = false,
    showKeybind = false
) {
    val speed = setting(
        NumberSetting(
            name = "Speed",
            defaultValue = 30.0,
            minimum = 5.0,
            maximum = 60.0,
            step = 1.0,
            description = "How fast should the smooth transition go, higher = faster"
        )
    )
}
