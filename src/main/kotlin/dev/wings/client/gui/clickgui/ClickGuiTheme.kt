package dev.wings.client.gui.clickgui

import dev.wings.client.gui.editor.settings.UiEditorSettings
import kotlin.math.roundToInt

object ClickGuiTheme {
    const val EXPANDER_WIDTH = 13

    const val TAB_BAR_TOP = 4
    const val TAB_BAR_HEIGHT = 16
    const val TAB_BAR_PADDING = 4
    const val TAB_PADDING = 8
    const val TAB_GAP = 2
    const val BUTTON_HEIGHT = 16

    private const val TAB_REFERENCE_WIDTH = 960f
    private const val TAB_REFERENCE_HEIGHT = 540f
    private const val TAB_MIN_SCALE = 0.75f

    data class TabMetrics(
        val barTop: Int,
        val barHeight: Int,
        val barPadding: Int,
        val tabPadding: Int,
        val gap: Int,
        val underline: Int,
        val contentTop: Int
    )

    // Keeps the tab bar from taking over the screen on smaller logical resolutions.
    fun tabMetrics(screenWidth: Int, screenHeight: Int): TabMetrics {
        val scale = minOf(
            1f,
            screenWidth / TAB_REFERENCE_WIDTH,
            screenHeight / TAB_REFERENCE_HEIGHT
        ).coerceAtLeast(TAB_MIN_SCALE)

        val barTop = (TAB_BAR_TOP * scale).roundToInt()
        val barHeight = maxOf(12, (TAB_BAR_HEIGHT * scale).roundToInt())
        val barPadding = maxOf(2, (TAB_BAR_PADDING * scale).roundToInt())
        val tabPadding = maxOf(3, (TAB_PADDING * scale).roundToInt())
        val gap = (TAB_GAP * scale).roundToInt().coerceAtLeast(1)
        val contentGap = maxOf(2, (5 * scale).roundToInt())

        return TabMetrics(
            barTop = barTop,
            barHeight = barHeight,
            barPadding = barPadding,
            tabPadding = tabPadding,
            gap = gap,
            underline = if (barHeight >= 14) 2 else 1,
            contentTop = barTop + barHeight + contentGap
        )
    }

    val accent: Int
        get() = opaque(UiEditorSettings.accentColor.value)

    val background: Int
        get() = opaque(UiEditorSettings.windowColor.value)

    val backdrop: Int
        get() = opaque(UiEditorSettings.backdropColor.value)

    val panelWidth: Int
        get() = UiEditorSettings.panelWidth.value.roundToInt()

    val panelHeader: Int
        get() = UiEditorSettings.panelHeaderHeight.value.roundToInt()

    val rowHeight: Int
        get() = UiEditorSettings.rowHeight.value.roundToInt()

    val settingHeight: Int
        get() = UiEditorSettings.settingHeight.value.roundToInt()

    val panelGap: Int
        get() = UiEditorSettings.panelGap.value.roundToInt()

    val marginX: Int
        get() = UiEditorSettings.screenMargin.value.roundToInt()

    val bottomMargin: Int
        get() = UiEditorSettings.bottomMargin.value.roundToInt()

    val screenTint: Int
        get() = withAlpha(backdrop, percentAlpha(UiEditorSettings.backdropOpacity.value))

    val screenGradient: Int
        get() = withAlpha(accent, percentAlpha(UiEditorSettings.glowStrength.value))

    val panelBody: Int
        get() = withAlpha(accent, percentAlpha(UiEditorSettings.panelOpacity.value))

    private val borderAlpha: Int
        get() = percentAlpha(UiEditorSettings.borderOpacity.value)

    val panelBorder: Int
        get() = if (UiEditorSettings.showBorders.value) {
            withAlpha(accent, borderAlpha)
        } else {
            0
        }

    val headerLine: Int
        get() = separatorColor(0.81)

    val rowEnabled: Int
        get() = withAlpha(accent, 0x5A)

    val rowLine: Int
        get() = separatorColor(0.81)

    val settingFill: Int
        get() = withAlpha(accent, 0x36)

    val settingHover: Int = 0x14FFFFFF

    val settingLine: Int
        get() = separatorColor(0.55)

    val text: Int
        get() = opaque(UiEditorSettings.textColor.value)

    val textEnabled: Int
        get() = opaque(UiEditorSettings.brightTextColor.value)

    val textHeader: Int
        get() = opaque(UiEditorSettings.brightTextColor.value)

    val textMuted: Int
        get() = opaque(UiEditorSettings.mutedTextColor.value)

    val tooltipBackground: Int
        get() = withAlpha(
            UiEditorSettings.tooltipColor.value,
            percentAlpha(UiEditorSettings.tooltipOpacity.value)
        )

    val tooltipBorder: Int
        get() = if (UiEditorSettings.showBorders.value) {
            withAlpha(accent, (borderAlpha * 0.93).roundToInt())
        } else {
            0
        }

    val tabBarBackground: Int
        get() = withAlpha(background, percentAlpha(UiEditorSettings.tabBarOpacity.value))

    val tabActive: Int
        get() = withAlpha(accent, 0x66)

    val tabHover: Int = 0x1FFFFFFF

    val windowBody: Int
        get() = withAlpha(background, percentAlpha(UiEditorSettings.windowOpacity.value))

    val buttonFill: Int
        get() = withAlpha(accent, 0x4D)

    val buttonHover: Int = 0x1FFFFFFF

    val buttonBorder: Int
        get() = if (UiEditorSettings.showBorders.value) {
            withAlpha(accent, (borderAlpha * 1.3).roundToInt().coerceIn(0, 255))
        } else {
            0
        }

    fun withAlpha(color: Int, alpha: Int): Int {
        return (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
    }

    fun opaque(color: Int): Int {
        return withAlpha(color, 0xFF)
    }

    private fun separatorColor(ratio: Double): Int {
        if (!UiEditorSettings.showSeparators.value) {
            return 0
        }
        return withAlpha(accent, (borderAlpha * ratio).roundToInt())
    }

    private fun percentAlpha(percent: Double): Int {
        return (percent.coerceIn(0.0, 100.0) / 100.0 * 255.0).roundToInt()
    }
}
