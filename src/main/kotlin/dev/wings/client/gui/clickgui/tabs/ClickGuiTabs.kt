package dev.wings.client.gui.clickgui.tabs

import net.minecraft.client.Minecraft

object ClickGuiTabs {
    val all: List<ClickGuiTab> = listOf(ModulesTab, GuiTab)

    fun open(tab: ClickGuiTab) {
        Minecraft.getInstance().gui.setScreen(tab.createScreen())
    }

    fun openModules() {
        open(ModulesTab)
    }
}
