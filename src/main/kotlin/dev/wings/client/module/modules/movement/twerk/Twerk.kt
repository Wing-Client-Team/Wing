package dev.wings.client.module.modules.movement

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.NumberSetting

object Twerk : Module(
    name = "Twerk",
    description = "Repeatedly sneaks and unsneaks.",
    category = ModuleTags.MOVEMENT
) {
    val delay = setting(
        NumberSetting(
            name = "Delay",
            defaultValue = 250.0,
            minimum = 50.0,
            maximum = 2000.0,
            step = 50.0,
            suffix = " ms",
            description = "How long to stay sneaking or standing before switching."
        )
    )

    private var sneaking = false
    private var lastToggle = 0L

    fun isForcingSneak(): Boolean = enabled && sneaking

    override fun onEnable() {
        sneaking = true
        lastToggle = System.currentTimeMillis()
    }

    override fun onDisable() {
        sneaking = false
    }

    override fun onTick() {
        val now = System.currentTimeMillis()
        if (now - lastToggle >= delay.value.toLong()) {
            sneaking = !sneaking
            lastToggle = now
        }
    }
}
