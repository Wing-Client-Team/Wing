package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block

// A set of blocks, saved as a list of block ids.
class BlockListSetting(
    name: String,
    description: String = "",
    configKey: String = name
) : Setting<Set<Block>>(name, emptySet(), description, configKey) {
    fun toggle(block: Block) {
        set(if (block in value) value - block else value + block)
    }

    fun ids(): String = value.joinToString(",") { BuiltInRegistries.BLOCK.getKey(it).toString() }

    // Skips ids that don't exist.
    fun setByIds(ids: String) {
        set(ids.split(',').mapNotNull { Identifier.tryParse(it) }
            .mapNotNull { BuiltInRegistries.BLOCK.getOptional(it).orElse(null) }
            .toSet())
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(ids())

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { setByIds(it.asString) }
    }
}
