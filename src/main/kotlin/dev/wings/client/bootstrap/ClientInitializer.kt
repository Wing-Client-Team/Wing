package dev.wings.client.bootstrap

import dev.wings.client.Wing
import dev.wings.client.config.ClickGuiLayout
import dev.wings.client.config.UiConfig
import dev.wings.client.gui.ClickGuiManager
import dev.wings.client.module.ModuleKeybinds
import dev.wings.client.module.ModuleManager
import dev.wings.client.shared.Shared
import net.fabricmc.api.EnvType
import net.fabricmc.loader.api.FabricLoader

class ClientInitializer {
    private var initialized = false

    fun initialize() {
        requireEnvironment()
        if (initialized) {
            return
        }

        initialized = true
        UiConfig.initialize()
        ClickGuiLayout.initialize()
        Shared.initialize()
        ModuleManager.initialize()
        ModuleKeybinds.initialize()
        ClickGuiManager.initialize()
        Wing.logger.info("Wing {} initialized", Wing.version)
    }

    private fun requireEnvironment() {
        val loader = FabricLoader.getInstance()
        check(loader.environmentType == EnvType.CLIENT) {
            "Wing is a client mod and cannot be initialized in a dedicated server environment"
        }
    }
}
