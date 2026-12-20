package dev.wings.client.gui.clickgui

import kotlin.math.roundToInt

// TODO: make the gui customizable instead of inheriting mio's gui
object ClickGuiTheme {
    const val PANEL_WIDTH = 99
    const val PANEL_HEADER = 14
    const val ROW_HEIGHT = 13
    const val SETTING_HEIGHT = 13
    const val PANEL_GAP = 3
    const val MARGIN_X = 10
    const val BOTTOM_MARGIN = 5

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

    val accent = 0xFFC794F4.toInt()

    val screenTint = 0x64200D30
    val screenGradient = 0x0FC794F4

    val panelBody = 0x1EC794F4
    val panelBorder = 0x6EC794F4
    val headerLine = 0x59C794F4
    val rowEnabled = 0x5AC794F4
    val rowLine = 0x59C794F4

    val settingFill = 0x36C794F4
    val settingHover = 0x14FFFFFF
    val settingLine = 0x3DC794F4

    val text = 0xFFE1E1E1.toInt()
    val textEnabled = 0xFFFFFFFF.toInt()
    val textHeader = 0xFFFFFFFF.toInt()
    val textMuted = 0xFFB8A6C9.toInt()

    val tooltipBackground = 0xE60A0A0A.toInt()
    val tooltipBorder = 0x66C794F4

    val tabBarBackground = 0xD9140A22.toInt()
    val tabActive = 0x66C794F4
    val tabHover = 0x1FFFFFFF
    val windowBody = 0xB3140A22.toInt()

    val buttonFill = 0x4DC794F4
    val buttonHover = 0x1FFFFFFF
    val buttonBorder = 0x8EC794F4.toInt()

    fun withAlpha(color: Int, alpha: Int): Int {
        return (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
    }
}
