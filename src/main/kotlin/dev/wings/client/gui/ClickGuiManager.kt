package dev.wings.client.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabs
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.input.KeyEvent

object ClickGuiManager {
    private var initialized = false
    private var openKeyDown = false
    private var suppressUntilRelease = false

    fun initialize() {
        if (initialized) {
            return
        }

        initialized = true
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            handleTick(client)
        }
    }

    fun matchesToggleKey(event: KeyEvent): Boolean {
        val key = ClickGuiSettings.openKey.value
        return key != InputConstants.UNKNOWN.value && event.key() == key
    }

    // True while the keypress that opened the GUI is still held. The same key
    // event can reach the newly opened screen after the tick that opened it,
    // which would otherwise close the GUI immediately.
    fun isToggleSuppressed(event: KeyEvent): Boolean {
        return suppressUntilRelease && matchesToggleKey(event)
    }

    // Prevents the next tick from reopening the GUI when it was closed by its
    // own keybind while the key is still held.
    fun consumeToggleKey() {
        openKeyDown = true
    }

    // Ignore the open key until it is released. Used after binding a key so the
    // keypress that finished the binding cannot immediately reopen the GUI.
    fun suppressToggleUntilRelease() {
        suppressUntilRelease = true
        openKeyDown = true
    }

    private fun handleTick(client: Minecraft) {
        val key = ClickGuiSettings.openKey.value
        if (key == InputConstants.UNKNOWN.value) {
            openKeyDown = false
            suppressUntilRelease = false
            return
        }

        val down = InputConstants.isKeyDown(key)
        if (suppressUntilRelease) {
            openKeyDown = down
            if (!down) {
                suppressUntilRelease = false
            }
            return
        }

        val pressed = down && !openKeyDown
        openKeyDown = down
        if (!pressed) {
            return
        }

        when (client.gui.screen()) {
            null, is TitleScreen -> {
                ClickGuiTabs.openModules()
                suppressUntilRelease = true
            }
            else -> Unit
        }
    }
}
