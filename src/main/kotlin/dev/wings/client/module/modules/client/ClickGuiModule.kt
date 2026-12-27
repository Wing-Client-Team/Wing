package dev.wings.client.module.modules.client

import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags

// settings row for the UI
object ClickGuiModule : Module(
    name = "Click GUI",
    description = "Settings for the ClickGUI",
    toggleable = false,
    showKeybind = false
) {
    val openKey = setting(ClickGuiSettings.openKey)
    val tooltips = setting(ClickGuiSettings.tooltips)
    val panelCollision = setting(ClickGuiSettings.panelCollision)
    val globalChat = setting(ClickGuiSettings.globalChat)
}
