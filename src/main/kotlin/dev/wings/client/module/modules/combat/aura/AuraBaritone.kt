package dev.wings.client.module.modules.combat

import dev.wings.client.Wing
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

// Pauses Baritone. Wing doesn't depend on it, so everything is looked up by name.
object AuraBaritone {
    private const val API = "baritone.api"
    private const val PRIORITY = 999.0

    private var paused = false
    private var registered = false

    val isInstalled: Boolean by lazy { runCatching { Class.forName("$API.BaritoneAPI") }.isSuccess }

    fun setPaused(value: Boolean) {
        paused = value
        if (!value || registered || !isInstalled) return
        registered = true
        runCatching { register() }.onFailure { Wing.logger.warn("Couldn't connect to Baritone", it) }
    }

    // Baritone asks its processes every tick, and the active one with the highest priority decides.
    private fun register() {
        val commandType = Class.forName("$API.process.PathingCommandType")
        val pause = commandType.getMethod("valueOf", String::class.java).invoke(null, "REQUEST_PAUSE")
        val command = Class.forName("$API.process.PathingCommand")
            .getConstructor(Class.forName("$API.pathing.goals.Goal"), commandType)
            .newInstance(null, pause)
        val processType = Class.forName("$API.process.IBaritoneProcess")
        val answer = InvocationHandler { proxy: Any, method: Method, arguments: Array<Any?>? ->
            when (method.name) {
                "isActive" -> paused
                "isTemporary" -> true
                "onTick" -> command
                "priority" -> PRIORITY
                "displayName", "displayName0", "toString" -> "Wing Aura"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === arguments?.firstOrNull()
                else -> null
            }
        }
        val process = Proxy.newProxyInstance(processType.classLoader, arrayOf(processType), answer)

        val provider = Class.forName("$API.BaritoneAPI").getMethod("getProvider").invoke(null)
        val baritone = Class.forName("$API.IBaritoneProvider").getMethod("getPrimaryBaritone").invoke(provider)
        val manager = Class.forName("$API.IBaritone").getMethod("getPathingControlManager").invoke(baritone)
        Class.forName("$API.pathing.calc.IPathingControlManager")
            .getMethod("registerProcess", processType).invoke(manager, process)
    }
}
