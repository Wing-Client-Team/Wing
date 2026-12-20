package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.clickgui.ClickGuiScreen
import net.minecraft.client.gui.screens.Screen

object ModulesTab : ClickGuiTab(
    "Modules",
    "Toggle modules and edit their settings."
) {
    override fun createScreen(): ClickGuiTabScreen = ClickGuiScreen()

    override fun isScreen(screen: Screen): Boolean = screen is ClickGuiScreen
}
