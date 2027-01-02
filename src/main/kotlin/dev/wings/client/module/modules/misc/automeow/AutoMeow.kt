package dev.wings.client.module.modules.misc

import com.mojang.blaze3d.platform.InputConstants
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.KeybindSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.Timer
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundSource

object AutoMeow : Module(
    name = "Auto Meow",
    description = "Plays a random meow every so often.",
    category = ModuleTags.MISC
) {
    private val SOUND = Identifier.fromNamespaceAndPath("wing", "automeow")

    val delay = setting(
        NumberSetting(
            name = "Delay",
            defaultValue = 10.0,
            minimum = 1.0,
            maximum = 120.0,
            step = 1.0,
            suffix = " s",
            description = "How long to wait between meows."
        )
    )

    val volume = setting(
        NumberSetting(
            name = "Volume",
            defaultValue = 100.0,
            minimum = 0.0,
            maximum = 100.0,
            step = 1.0,
            suffix = "%",
            description = "How loud the meows play."
        )
    )

    val meowKey = setting(
        KeybindSetting(
            name = "Meow Key",
            description = "Press this key while the module is enabled to meow."
        )
    )

    private val timer = Timer()
    private var keyDown = false

    override fun onEnable() {
        timer.restart()
        keyDown = false
    }

    override fun onDisable() {
        keyDown = false
    }

    override fun onTick() {
        val minecraft = Minecraft.getInstance()
        if (minecraft.player == null) return
        if (pressedMeowKey(minecraft)) {
            timer.restart()
            play(minecraft)
            return
        }
        if (!timer.passed(delay.value * 1000.0)) return
        timer.restart()
        play(minecraft)
    }

    private fun pressedMeowKey(minecraft: Minecraft): Boolean {
        val key = meowKey.value
        val down = key != InputConstants.UNKNOWN.value &&
            minecraft.gui.screen() == null &&
            InputConstants.isKeyDown(key)
        val pressed = down && !keyDown
        keyDown = down
        return pressed
    }

    private fun play(minecraft: Minecraft) {
        val sound = SimpleSoundInstance(
            SOUND,
            SoundSource.PLAYERS,
            (volume.value / 100.0).toFloat(),
            1.0f,
            SoundInstance.createUnseededRandom(),
            false,
            0,
            SoundInstance.Attenuation.NONE,
            0.0,
            0.0,
            0.0,
            true
        )
        minecraft.soundManager.play(sound)
    }
}
