package dev.wings.client.gui.editor.presets

import dev.wings.client.gui.editor.model.ThemePreset
import dev.wings.client.gui.editor.settings.UiEditorSettings

internal object UiEditorPresets {
    val all: List<ThemePreset> = listOf(
        ThemePreset(
            name = "Lavender",
            accent = 0xC794F4,
            window = 0x140A22,
            backdrop = 0x200D30
        ),
        ThemePreset(
            name = "Ocean",
            accent = 0x7CC4F8,
            window = 0x081622,
            backdrop = 0x0A2236,
            mutedText = 0xA9C6DA,
            panelOpacity = 16.0,
            backdropOpacity = 44.0,
            panelWidth = 103.0
        ),
        ThemePreset(
            name = "Ember",
            accent = 0xF29B6B,
            window = 0x1B0C0A,
            backdrop = 0x2B120C,
            mutedText = 0xD9B3A3,
            panelOpacity = 15.0,
            backdropOpacity = 42.0,
            panelWidth = 99.0
        ),
        ThemePreset(
            name = "Forest",
            accent = 0x78D6A6,
            window = 0x081811,
            backdrop = 0x0C2619,
            mutedText = 0xA8CBBB,
            panelOpacity = 15.0,
            backdropOpacity = 42.0,
            panelWidth = 103.0
        ),
        ThemePreset(
            name = "Rose",
            accent = 0xF48FB8,
            window = 0x1B0B18,
            backdrop = 0x2B1026,
            mutedText = 0xD8AEC1,
            panelOpacity = 15.0,
            backdropOpacity = 42.0,
            panelWidth = 99.0
        ),
        ThemePreset(
            name = "Mono",
            accent = 0xE2E2E2,
            window = 0x101012,
            backdrop = 0x1B1B20,
            mutedText = 0xA8A8B2,
            panelOpacity = 14.0,
            backdropOpacity = 40.0,
            panelWidth = 99.0
        ),
        ThemePreset(
            name = "Christmas",
            accent = 0xE0434E,
            window = 0x0B1F14,
            backdrop = 0x103322,
            text = 0xEAF3E6,
            brightText = 0xFFFFFF,
            mutedText = 0xA8C9B3,
            tooltip = 0x07140D,
            panelOpacity = 17.0,
            windowOpacity = 78.0,
            tabBarOpacity = 88.0,
            tooltipOpacity = 94.0,
            borderOpacity = 50.0,
            backdropOpacity = 45.0,
            glowStrength = 10.0,
            panelWidth = 99.0,
            snowfall = true,
            festiveDecorations = true
        )
    )

    fun apply(preset: ThemePreset) {
        UiEditorSettings.accentColor.set(preset.accent)
        UiEditorSettings.windowColor.set(preset.window)
        UiEditorSettings.backdropColor.set(preset.backdrop)
        UiEditorSettings.textColor.set(preset.text)
        UiEditorSettings.brightTextColor.set(preset.brightText)
        UiEditorSettings.mutedTextColor.set(preset.mutedText)
        UiEditorSettings.tooltipColor.set(preset.tooltip)
        UiEditorSettings.panelOpacity.set(preset.panelOpacity)
        UiEditorSettings.windowOpacity.set(preset.windowOpacity)
        UiEditorSettings.tabBarOpacity.set(preset.tabBarOpacity)
        UiEditorSettings.tooltipOpacity.set(preset.tooltipOpacity)
        UiEditorSettings.borderOpacity.set(preset.borderOpacity)
        UiEditorSettings.backdropOpacity.set(preset.backdropOpacity)
        UiEditorSettings.glowStrength.set(preset.glowStrength)
        UiEditorSettings.panelWidth.set(preset.panelWidth)
        UiEditorSettings.panelHeaderHeight.set(preset.panelHeaderHeight)
        UiEditorSettings.rowHeight.set(preset.rowHeight)
        UiEditorSettings.settingHeight.set(preset.settingHeight)
        UiEditorSettings.panelGap.set(preset.panelGap)
        UiEditorSettings.screenMargin.set(preset.screenMargin)
        UiEditorSettings.bottomMargin.set(preset.bottomMargin)
        UiEditorSettings.showBorders.set(preset.showBorders)
        UiEditorSettings.showSeparators.set(preset.showSeparators)
        UiEditorSettings.snowfall.set(preset.snowfall)
        UiEditorSettings.festiveDecorations.set(preset.festiveDecorations)
    }

    fun isSelected(preset: ThemePreset): Boolean {
        return UiEditorSettings.accentColor.value == preset.accent &&
            UiEditorSettings.windowColor.value == preset.window &&
            UiEditorSettings.backdropColor.value == preset.backdrop &&
            UiEditorSettings.textColor.value == preset.text &&
            UiEditorSettings.brightTextColor.value == preset.brightText &&
            UiEditorSettings.mutedTextColor.value == preset.mutedText &&
            UiEditorSettings.tooltipColor.value == preset.tooltip &&
            UiEditorSettings.panelOpacity.value == preset.panelOpacity &&
            UiEditorSettings.windowOpacity.value == preset.windowOpacity &&
            UiEditorSettings.tabBarOpacity.value == preset.tabBarOpacity &&
            UiEditorSettings.tooltipOpacity.value == preset.tooltipOpacity &&
            UiEditorSettings.borderOpacity.value == preset.borderOpacity &&
            UiEditorSettings.backdropOpacity.value == preset.backdropOpacity &&
            UiEditorSettings.glowStrength.value == preset.glowStrength &&
            UiEditorSettings.panelWidth.value == preset.panelWidth &&
            UiEditorSettings.panelHeaderHeight.value == preset.panelHeaderHeight &&
            UiEditorSettings.rowHeight.value == preset.rowHeight &&
            UiEditorSettings.settingHeight.value == preset.settingHeight &&
            UiEditorSettings.panelGap.value == preset.panelGap &&
            UiEditorSettings.screenMargin.value == preset.screenMargin &&
            UiEditorSettings.bottomMargin.value == preset.bottomMargin &&
            UiEditorSettings.showBorders.value == preset.showBorders &&
            UiEditorSettings.showSeparators.value == preset.showSeparators &&
            UiEditorSettings.snowfall.value == preset.snowfall &&
            UiEditorSettings.festiveDecorations.value == preset.festiveDecorations
    }
}
