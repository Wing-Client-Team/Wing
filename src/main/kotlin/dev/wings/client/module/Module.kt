package dev.wings.client.module

import androidx.compose.runtime.mutableStateOf
import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.Setting

enum class BindMode {
    TOGGLE,
    HOLD
}

 // class for every toggleable module.
abstract class Module(
    val name: String,
    val description: String,
    category: ModuleTags? = null,
    val toggleable: Boolean = true,
    val persistEnabled: Boolean = true,
    showKeybind: Boolean = true,
    parent: Module? = null,
    // Key in the config file. Set it where a short name could clash with another module.
    val configKey: String = name
) {
    private val explicitCategory: ModuleTags? = category

    val keybind = KeybindSetting(
        name = "Bind",
        defaultValue = InputConstants.UNKNOWN.value,
        description = "Press this key to activate the module."
    )

    val bindMode = EnumSetting(
        name = "Mode",
        defaultValue = BindMode.TOGGLE,
        values = BindMode.entries,
        description = "Toggle: press to switch on or off. Hold: active only while the key is held."
    )

    private val registeredSettings = mutableListOf<Setting<*>>()
    private val registeredSubModules = mutableListOf<Module>()
    private val changeListeners = mutableListOf<() -> Unit>()

    // The ClickGUI hides a sub-module while this returns false.
    var visibleIf: () -> Boolean = { true }

    var parent: Module? = parent
        private set

    init {
        if (showKeybind) {
            registeredSettings += keybind
            registeredSettings += bindMode
        }
        this.parent?.attachChild(this)
    }

    val category: ModuleTags
        get() = explicitCategory ?: parent?.category
            ?: error("Module \"$name\" must define a category or a parent.")

    val settings: List<Setting<*>>
        get() = registeredSettings

    val subModules: List<Module>
        get() = registeredSubModules

    // Compose state, so open screens redraw when the module is toggled.
    private val enabledState = mutableStateOf(false)
    val enabled: Boolean
        get() = enabledState.value

    protected fun <T : Setting<*>> setting(setting: T): T {
        registeredSettings += setting
        return setting
    }

    protected fun <T : Module> subModule(module: T): T {
        attachChild(module)
        return module
    }

    internal fun attachChild(child: Module) {
        var ancestor: Module? = this
        while (ancestor != null) {
            if (ancestor === child) {
                error("Module \"${child.name}\" cannot be its own ancestor.")
            }
            ancestor = ancestor.parent
        }
        if (child.parent != null && child.parent !== this) {
            error("Module \"${child.name}\" already has parent \"${child.parent?.name}\".")
        }
        child.parent = this
        if (child !in registeredSubModules) {
            registeredSubModules += child
        }
    }

    fun allSubModules(): List<Module> {
        return registeredSubModules.flatMap { child ->
            listOf(child) + child.allSubModules()
        }
    }

    fun onChange(listener: () -> Unit) {
        changeListeners += listener
    }

    fun toggle() {
        setEnabled(!enabled)
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) {
            return
        }

        enabledState.value = value
        if (value) {
            onEnable()
        } else {
            onDisable()
        }

        changeListeners.forEach { listener -> listener() }
    }

    open fun onEnable() = Unit

    open fun onDisable() = Unit

    open fun onTick() = Unit
}
