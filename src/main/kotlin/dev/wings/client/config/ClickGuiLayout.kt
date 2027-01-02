package dev.wings.client.config

import com.google.gson.JsonObject
import dev.wings.client.module.ModuleTags

// Stores saved category panel positions in wing/clickgui-layout.json.
object ClickGuiLayout : JsonConfigFile("clickgui-layout.json") {
    override val schemaVersion: Int = 1

    private const val POSITIONS_KEY = "positions"
    private const val X_KEY = "x"
    private const val Y_KEY = "y"

    private val positions = mutableMapOf<ModuleTags, PanelPosition>()

    data class PanelPosition(val x: Int, val y: Int)

    fun initialize() {
        initializeConfig {}
    }

    fun positions(): Map<ModuleTags, PanelPosition> = positions.toMap()

    fun update(newPositions: Map<ModuleTags, PanelPosition>) {
        if (positions == newPositions) {
            return
        }

        positions.clear()
        positions.putAll(newPositions)
        markDirty()
    }

    fun clear() {
        if (positions.isEmpty()) {
            return
        }
        positions.clear()
        markDirty()
    }

    override fun read(root: JsonObject) {
        positions.clear()
        val positionsJson = root.get(POSITIONS_KEY)
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return

        positionsJson.entrySet().forEach { (key, value) ->
            val tag = ModuleTags.entries.firstOrNull { it.name == key } ?: return@forEach
            val entry = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val x = entry.intOrNull(X_KEY) ?: return@forEach
            val y = entry.intOrNull(Y_KEY) ?: return@forEach
            positions[tag] = PanelPosition(x, y)
        }
    }

    override fun write(root: JsonObject) {
        val positionsJson = JsonObject()
        positions.forEach { (tag, position) ->
            val entry = JsonObject()
            entry.addProperty(X_KEY, position.x)
            entry.addProperty(Y_KEY, position.y)
            positionsJson.add(tag.name, entry)
        }
        root.add(POSITIONS_KEY, positionsJson)
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val primitive = get(key)
            ?.takeIf { it.isJsonPrimitive }
            ?.asJsonPrimitive
            ?: return null
        return if (primitive.isNumber) primitive.asInt else null
    }
}
