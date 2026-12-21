package dev.wings.client.module

import dev.wings.client.module.modules.client.ClickGuiModule
import dev.wings.client.module.modules.movement.Sprint
import dev.wings.client.module.modules.render.Fullbright
import dev.wings.client.module.modules.render.Zoom

object ModuleRegistery {
    private val modulesByTag = LinkedHashMap<ModuleTags, MutableList<Module>>()
    private var initialized = false

    fun initialize() {
        if (initialized) {
            return
        }

        initialized = true
        register(Sprint)
        register(Zoom)
        register(Fullbright)
        register(ClickGuiModule)
    }

    fun register(module: Module) {
        modulesByTag.getOrPut(module.category) { mutableListOf() }.add(module)
    }

    fun modules(tag: ModuleTags): List<Module> = modulesByTag[tag].orEmpty()

    fun all(): List<Module> = modulesByTag.values.flatten()

    fun populatedTags(): List<ModuleTags> = ModuleTags.entries.filter { modules(it).isNotEmpty() }
}
