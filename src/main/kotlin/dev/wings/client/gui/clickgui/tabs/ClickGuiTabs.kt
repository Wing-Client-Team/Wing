package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.clickgui.gchat.ui.GChatTab
import dev.wings.client.gui.editor.screen.UiEditorTab
import net.minecraft.client.Minecraft

object ClickGuiTabs {
    val all: List<ClickGuiTab> = listOf(ModulesTab, GuiTab, UiEditorTab, GChatTab)

    val visible: List<ClickGuiTab>
        get() = all.filter { tab -> tab.isVisible() }

    fun open(tab: ClickGuiTab) {
        val target = if (tab.isVisible()) {
            tab
        } else {
            visible.firstOrNull() ?: ModulesTab
        }
        Minecraft.getInstance().gui.setScreen(target.createScreen())
    }

    fun openModules() {
        open(ModulesTab)
    }
}
