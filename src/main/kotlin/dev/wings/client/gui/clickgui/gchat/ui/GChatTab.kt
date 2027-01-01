package dev.wings.client.gui.clickgui.gchat.ui

import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.tabs.ClickGuiTab
import net.minecraft.client.gui.screens.Screen

object GChatTab : ClickGuiTab(
    "Global Chat",
    "Chat with others!"
) {
    override fun createScreen(): Screen = GChatScreen()

    override fun isScreen(screen: Screen): Boolean = screen is GChatScreen

    override fun isVisible(): Boolean = ClickGuiSettings.globalChat.value
}
