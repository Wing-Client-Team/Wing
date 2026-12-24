package dev.wings.client.gui.clickgui.tabs

import net.minecraft.client.gui.screens.Screen

// A top-level ClickGUI tab. Every tab owns a separate Screen instance.
abstract class ClickGuiTab(
    val name: String,
    val description: String
) {
    abstract fun createScreen(): ClickGuiTabScreen

    abstract fun isScreen(screen: Screen): Boolean

    open fun isVisible(): Boolean = true
}
