package dev.wings.client.module

import dev.wings.client.module.modules.combat.Aura
import dev.wings.client.module.modules.combat.AutoArmor
import dev.wings.client.module.modules.combat.AutoCrystal
import dev.wings.client.module.modules.combat.AutoTotem
import dev.wings.client.module.modules.combat.Criticals
import dev.wings.client.module.modules.combat.Surround
import dev.wings.client.module.modules.misc.AutoMeow
import dev.wings.client.module.modules.movement.AutoSneak
import dev.wings.client.module.modules.movement.ElytraFly
import dev.wings.client.module.modules.movement.Sprint
import dev.wings.client.module.modules.movement.Twerk
import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.module.modules.render.BlockSelection
import dev.wings.client.module.modules.render.Freecam
import dev.wings.client.module.modules.render.Fullbright
import dev.wings.client.module.modules.render.Zoom

object ModuleRegistry {
    private val modulesByTag = LinkedHashMap<ModuleTags, MutableList<Module>>()
    private var initialized = false

    fun initialize() {
        if (initialized) {
            return
        }

        initialized = true
        register(Sprint)
        register(AutoSneak)
        register(Twerk)
        register(ElytraFly)
        register(Zoom)
        register(Fullbright)
        register(BlockSelection)
        register(Freecam)
        register(AutoCrystal)
        register(SpeedMine)
        register(Aura)
        register(AutoTotem)
        register(Criticals)
        register(Surround)
        register(AutoArmor)
        register(AutoMeow)
    }

    fun register(module: Module) {
        val root = rootModule(module)
        val roots = modulesByTag.getOrPut(root.category) { mutableListOf() }
        if (root !in roots) {
            roots += root
        }
    }

    fun modules(tag: ModuleTags): List<Module> = modulesByTag[tag].orEmpty()

    fun all(): List<Module> = modulesByTag.values.flatten().flatMap { module ->
        listOf(module) + module.allSubModules()
    }

    fun populatedTags(): List<ModuleTags> = ModuleTags.entries.filter { modules(it).isNotEmpty() }

    private fun rootModule(module: Module): Module {
        var current = module
        while (true) {
            current = current.parent ?: return current
        }
    }
}
