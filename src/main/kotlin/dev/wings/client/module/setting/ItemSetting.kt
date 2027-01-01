package dev.wings.client.module.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items

// One item, stored as its id. Empty means none.
class ItemSetting(
    name: String,
    description: String = "",
    configKey: String = name
) : Setting<String>(name, "", description, configKey) {
    val item: Item?
        get() = Identifier.tryParse(value)
            ?.let { BuiltInRegistries.ITEM.getValue(it) }
            ?.takeIf { it != Items.AIR }

    fun pick(item: Item) {
        set(if (item == Items.AIR) "" else BuiltInRegistries.ITEM.getKey(item).toString())
    }

    override fun encodeJson(): JsonElement = JsonPrimitive(value)

    override fun decodeJson(element: JsonElement) {
        decodePrimitive(element) { set(it.asString) }
    }
}
