package dev.wings.client.module

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents

object ModuleKeybinds {
    private val previousDown = HashMap<Module, Boolean>()
    private var initialized = false

    fun initialize() {
        if (initialized) {
            return
        }

        initialized = true
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val canToggle = client.gui.screen() == null && client.player != null

            ModuleRegistry.all().forEach { module ->
                if (!module.toggleable) {
                    return@forEach
                }

                val key = module.keybind.value
                if (key == InputConstants.UNKNOWN.value) {
                    previousDown[module] = false
                    return@forEach
                }

                val wasDown = previousDown[module] == true
                val down = InputConstants.isKeyDown(key)
                val pressed = down && !wasDown
                previousDown[module] = down

                when (module.bindMode.value) {
                    BindMode.TOGGLE -> if (pressed && canToggle) {
                        module.toggle()
                    }

                    BindMode.HOLD -> when {
                        pressed && canToggle -> module.setEnabled(true)
                        wasDown && !down -> module.setEnabled(false)
                    }
                }
            }
        }
    }
}
