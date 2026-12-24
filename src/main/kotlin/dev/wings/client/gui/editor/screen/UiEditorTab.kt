package dev.wings.client.gui.editor.screen

import dev.wings.client.gui.clickgui.tabs.ClickGuiTab
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabScreen
import net.minecraft.client.gui.screens.Screen

object UiEditorTab : ClickGuiTab(
    "UI Editor",
    "Customize ClickGUI colors, surfaces, layout, and options."
) {
    override fun createScreen(): ClickGuiTabScreen = UiEditorScreen()

    override fun isScreen(screen: Screen): Boolean = screen is UiEditorScreen
}
