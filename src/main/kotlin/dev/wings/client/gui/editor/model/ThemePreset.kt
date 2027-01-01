package dev.wings.client.gui.editor.model

internal data class ThemePreset(
    val name: String,
    val accent: Int,
    val window: Int,
    val backdrop: Int,
    val text: Int = 0xE1E1E1,
    val brightText: Int = 0xFFFFFF,
    val mutedText: Int = 0xB8A6C9,
    val tooltip: Int = 0x0A0A0A,
    val panelOpacity: Double = 12.0,
    val windowOpacity: Double = 70.0,
    val tabBarOpacity: Double = 85.0,
    val tooltipOpacity: Double = 90.0,
    val borderOpacity: Double = 43.0,
    val backdropOpacity: Double = 39.0,
    val glowStrength: Double = 6.0,
    val panelWidth: Double = 99.0,
    val panelHeaderHeight: Double = 14.0,
    val rowHeight: Double = 13.0,
    val settingHeight: Double = 13.0,
    val panelGap: Double = 3.0,
    val screenMargin: Double = 10.0,
    val bottomMargin: Double = 5.0,
    val showBorders: Boolean = true,
    val showSeparators: Boolean = true
)
