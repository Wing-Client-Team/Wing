package dev.wings.client.module.setting

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items

// One item, stored as its id. Empty means none.
class ItemSetting(
    name: String,
    description: String = ""
) : Setting<String>(name, "", description) {
    val item: Item?
        get() = Identifier.tryParse(value)
            ?.let { BuiltInRegistries.ITEM.getValue(it) }
            ?.takeIf { it != Items.AIR }

    fun pick(item: Item) {
        set(if (item == Items.AIR) "" else BuiltInRegistries.ITEM.getKey(item).toString())
    }
}
