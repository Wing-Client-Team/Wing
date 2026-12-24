package dev.wings.client.gui.editor.settings

import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.ColorSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting

// Appearance settings controlled from the UI Editor tab.
object UiEditorSettings {
    val accentColor = ColorSetting(
        name = "Accent Color",
        defaultValue = 0xC794F4,
        description = "Primary highlight color used across the ClickGUI."
    )

    val windowColor = ColorSetting(
        name = "Window Color",
        defaultValue = 0x140A22,
        description = "Base color of panels, windows, and the tab bar."
    )

    val backdropColor = ColorSetting(
        name = "Backdrop Color",
        defaultValue = 0x200D30,
        description = "Color that dims and tints the screen behind the ClickGUI."
    )

    val textColor = ColorSetting(
        name = "Text Color",
        defaultValue = 0xE1E1E1,
        description = "Primary text color used for module names and setting labels."
    )

    val brightTextColor = ColorSetting(
        name = "Highlight Text Color",
        defaultValue = 0xFFFFFF,
        description = "Bright text color used for enabled modules, headers, and active values."
    )

    val mutedTextColor = ColorSetting(
        name = "Muted Text Color",
        defaultValue = 0xB8A6C9,
        description = "Secondary text color used for tab labels, tooltips, and editor headings."
    )

    val tooltipColor = ColorSetting(
        name = "Tooltip Color",
        defaultValue = 0x0A0A0A,
        description = "Background color of tooltips."
    )

    val panelOpacity = NumberSetting(
        name = "Panel Fill",
        defaultValue = 12.0,
        minimum = 0.0,
        maximum = 100.0,
        step = 1.0,
        suffix = "%",
        description = "How strongly category panels and headers are filled with the accent color."
    )

    val windowOpacity = NumberSetting(
        name = "Window Opacity",
        defaultValue = 70.0,
        minimum = 0.0,
        maximum = 100.0,
        step = 1.0,
        suffix = "%",
        description = "Opacity of tab windows, editor panels, and preview frames."
    )

    val tabBarOpacity = NumberSetting(
        name = "Tab Bar Opacity",
        defaultValue = 85.0,
        minimum = 0.0,
        maximum = 100.0,
        step = 1.0,
        suffix = "%",
        description = "Opacity of the tab bar background."
    )

    val tooltipOpacity = NumberSetting(
        name = "Tooltip Opacity",
        defaultValue = 90.0,
        minimum = 10.0,
        maximum = 100.0,
        step = 1.0,
        suffix = "%",
        description = "Opacity of tooltip backgrounds."
    )

    val borderOpacity = NumberSetting(
        name = "Border Opacity",
        defaultValue = 43.0,
        minimum = 0.0,
        maximum = 100.0,
        step = 1.0,
        suffix = "%",
        description = "Opacity of panel borders, dividers, lines, and buttons."
    )

    val backdropOpacity = NumberSetting(
        name = "Backdrop Dim",
        defaultValue = 39.0,
        minimum = 0.0,
        maximum = 80.0,
        step = 1.0,
        suffix = "%",
        description = "How strongly the backdrop color dims the screen behind the ClickGUI."
    )

    val glowStrength = NumberSetting(
        name = "Backdrop Glow",
        defaultValue = 6.0,
        minimum = 0.0,
        maximum = 25.0,
        step = 1.0,
        suffix = "%",
        description = "Strength of the accent glow gradient across the screen backdrop."
    )

    val panelWidth = NumberSetting(
        name = "Panel Width",
        defaultValue = 99.0,
        minimum = 80.0,
        maximum = 160.0,
        step = 1.0,
        suffix = "px",
        description = "Width of every category panel, in pixels."
    )

    val panelHeaderHeight = NumberSetting(
        name = "Header Height",
        defaultValue = 14.0,
        minimum = 11.0,
        maximum = 24.0,
        step = 1.0,
        suffix = "px",
        description = "Height of panel and window headers, in pixels."
    )

    val rowHeight = NumberSetting(
        name = "Module Row Height",
        defaultValue = 13.0,
        minimum = 11.0,
        maximum = 22.0,
        step = 1.0,
        suffix = "px",
        description = "Height of each module row, in pixels."
    )

    val settingHeight = NumberSetting(
        name = "Control Height",
        defaultValue = 13.0,
        minimum = 11.0,
        maximum = 20.0,
        step = 1.0,
        suffix = "px",
        description = "Height of setting controls and sliders, in pixels."
    )

    val panelGap = NumberSetting(
        name = "Panel Gap",
        defaultValue = 3.0,
        minimum = 0.0,
        maximum = 12.0,
        step = 1.0,
        suffix = "px",
        description = "Spacing kept between category panels when they are arranged."
    )

    val screenMargin = NumberSetting(
        name = "Screen Margin",
        defaultValue = 10.0,
        minimum = 0.0,
        maximum = 40.0,
        step = 1.0,
        suffix = "px",
        description = "Horizontal margin used when category panels are auto-arranged."
    )

    val bottomMargin = NumberSetting(
        name = "Bottom Margin",
        defaultValue = 5.0,
        minimum = 0.0,
        maximum = 20.0,
        step = 1.0,
        suffix = "px",
        description = "Space kept between panels and the bottom of the screen."
    )

    val showBorders = BooleanSetting(
        name = "Show Borders",
        defaultValue = true,
        description = "Draw borders around panels, windows, buttons, and tooltips."
    )

    val showSeparators = BooleanSetting(
        name = "Show Separators",
        defaultValue = true,
        description = "Draw divider lines under headers, module rows, and settings."
    )

    val snowfall = BooleanSetting(
        name = "Snowfall",
        defaultValue = false,
        description = "Let snowflakes fall across the ClickGUI backdrop."
    )

    val festiveDecorations = BooleanSetting(
        name = "Holiday Decorations",
        defaultValue = false,
        description = "Draw Christmas lights, snowy caps, candy-cane stripes, and a small tree."
    )

    val colorSettings: List<ColorSetting> = listOf(
        accentColor,
        windowColor,
        backdropColor,
        textColor,
        brightTextColor,
        mutedTextColor,
        tooltipColor
    )

    val surfaceSettings: List<NumberSetting> = listOf(
        panelOpacity,
        windowOpacity,
        tabBarOpacity,
        tooltipOpacity,
        borderOpacity,
        backdropOpacity,
        glowStrength
    )

    val layoutSettings: List<NumberSetting> = listOf(
        panelWidth,
        panelHeaderHeight,
        rowHeight,
        settingHeight,
        panelGap,
        screenMargin,
        bottomMargin
    )

    val optionSettings: List<BooleanSetting> = listOf(
        showBorders,
        showSeparators,
        snowfall,
        festiveDecorations
    )

    val all: List<Setting<*>> = buildList {
        addAll(colorSettings)
        addAll(surfaceSettings)
        addAll(layoutSettings)
        addAll(optionSettings)
    }

    fun reset() {
        all.forEach { setting -> setting.reset() }
    }
}
