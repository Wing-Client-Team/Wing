package dev.wings.client.config

import com.google.gson.JsonObject
import dev.wings.client.gui.editor.settings.UiEditorSettings

// Stores UI Editor appearance settings in wing/ui-config.json.
object UiConfig : JsonConfigFile("ui-config.json") {
    override val schemaVersion: Int = 1

    fun initialize() {
        initializeConfig {
            watch(UiEditorSettings.all)
        }
    }

    override fun read(root: JsonObject) {
        SettingJson.applyAll(UiEditorSettings.all, root, "UI Editor")
    }

    override fun write(root: JsonObject) {
        SettingJson.writeAll(UiEditorSettings.all, root)
    }
}
