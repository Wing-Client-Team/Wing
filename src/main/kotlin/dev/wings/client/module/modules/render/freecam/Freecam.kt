package dev.wings.client.module.modules.render

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.NumberSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.player.ClientInput
import net.minecraft.client.player.KeyboardInput
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Input
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Freecam : Module(
    name = "Freecam",
    description = "Detaches the camera so you can fly around while your player stays in place.",
    category = ModuleTags.RENDER,
    persistEnabled = false
) {
    private const val FAST_SPEED_MULTIPLIER = 2.0

    val horizontalSpeed = setting(
        NumberSetting(
            name = "Horizontal Speed",
            defaultValue = 10.0,
            minimum = 1.0,
            maximum = 50.0,
            step = 0.5,
            suffix = " blocks/s",
            description = "How fast the freecam moves horizontally."
        )
    )

    val verticalSpeed = setting(
        NumberSetting(
            name = "Vertical Speed",
            defaultValue = 7.0,
            minimum = 1.0,
            maximum = 50.0,
            step = 0.5,
            suffix = " blocks/s",
            description = "How fast the freecam moves vertically."
        )
    )

    private var activePlayer: LocalPlayer? = null
    private var savedInput: ClientInput? = null
    private var placeholderInput: ClientInput? = null
    private var captured = false
    private var hudHiddenBeforeFreecam: Boolean? = null

    private var position = Vec3.ZERO
    private var previousPosition = Vec3.ZERO
    private var cameraYRot = 0f
    private var cameraXRot = 0f

    override fun onEnable() {
        reset()
        val player = Minecraft.getInstance().player
        if (player != null) {
            capture(player)
        }
    }

    override fun onDisable() {
        reset()
    }

    override fun onTick() {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player
        if (player == null || minecraft.level == null) {
            // Never carry freecam over into a disconnected or newly joined world.
            setEnabled(false)
            return
        }

        if (!captured || activePlayer !== player) {
            setEnabled(false)
            return
        }

        previousPosition = position

        // Do not fly around while a screen is open.
        if (minecraft.gui.screen() != null) {
            return
        }

        val options = minecraft.options
        val forwardInput =
            (if (options.keyUp.isDown) 1.0 else 0.0) - (if (options.keyDown.isDown) 1.0 else 0.0)
        val strafeInput =
            (if (options.keyRight.isDown) 1.0 else 0.0) - (if (options.keyLeft.isDown) 1.0 else 0.0)
        val verticalInput =
            (if (options.keyJump.isDown) 1.0 else 0.0) - (if (options.keyShift.isDown) 1.0 else 0.0)

        // Ctrl speeds the camera up.
        val speedMultiplier = if (options.keySprint.isDown) FAST_SPEED_MULTIPLIER else 1.0

        var directionX = 0.0
        var directionZ = 0.0
        if (forwardInput != 0.0 || strafeInput != 0.0) {
            val yawRadians = Math.toRadians(cameraYRot.toDouble())
            val sinYaw = sin(yawRadians)
            val cosYaw = cos(yawRadians)

            // Forward is (-sin(yaw), 0, cos(yaw)); right is (-cos(yaw), 0, -sin(yaw)).
            val forwardX = -sinYaw
            val forwardZ = cosYaw
            val rightX = -cosYaw
            val rightZ = -sinYaw

            directionX = forwardX * forwardInput + rightX * strafeInput
            directionZ = forwardZ * forwardInput + rightZ * strafeInput

            val length = sqrt(directionX * directionX + directionZ * directionZ)
            if (length > 0.0) {
                directionX /= length
                directionZ /= length
            }
        }

        val tickSeconds = 1.0 / 20.0
        val horizontalDistance = horizontalSpeed.value * speedMultiplier * tickSeconds
        val verticalDistance = verticalSpeed.value * speedMultiplier * tickSeconds
        val offsetX = directionX * horizontalDistance
        val offsetY = verticalInput * verticalDistance
        val offsetZ = directionZ * horizontalDistance

        if (offsetX != 0.0 || offsetY != 0.0 || offsetZ != 0.0) {
            position = position.add(offsetX, offsetY, offsetZ)
        }
    }

    // Returns true when the mouse turn was consumed by the freecam camera.
    fun handleTurn(player: LocalPlayer, yawDelta: Double, pitchDelta: Double): Boolean {
        if (!isActivePlayer(player)) {
            return false
        }

        cameraYRot += (yawDelta * 0.15).toFloat()
        cameraXRot = (cameraXRot + (pitchDelta * 0.15).toFloat()).coerceIn(-90f, 90f)
        return true
    }

    fun isActive(): Boolean {
        return captured && enabled && activePlayer === Minecraft.getInstance().player
    }

    fun isActivePlayer(player: LocalPlayer): Boolean {
        return captured && enabled && activePlayer === player &&
            activePlayer === Minecraft.getInstance().player
    }

    fun renderPosition(partialTicks: Float): Vec3 {
        return previousPosition.lerp(position, partialTicks.coerceIn(0f, 1f).toDouble())
    }

    fun renderYaw(): Float = cameraYRot

    fun renderPitch(): Float = cameraXRot

    private fun capture(player: LocalPlayer) {
        activePlayer = player
        captured = true
        position = player.getEyePosition()
        previousPosition = position
        cameraYRot = player.getYRot()
        cameraXRot = player.getXRot()

        val placeholder = ClientInput()
        placeholder.keyPresses = Input.EMPTY
        savedInput = player.input
        placeholderInput = placeholder
        player.input = placeholder
        player.isSprinting = false
        player.setDeltaMovement(Vec3.ZERO)
        val minecraft = Minecraft.getInstance()
        hideHud(minecraft)
        // Rebuild chunk visibility sets so occlusion culling does not hide geometry around the freecam.
        minecraft.levelExtractor.allChanged()
    }

    private fun hideHud(minecraft: Minecraft) {
        if (hudHiddenBeforeFreecam != null) {
            return
        }

        val hud = minecraft.gui.hud
        hudHiddenBeforeFreecam = hud.isHidden
        if (!hud.isHidden) {
            hud.toggle()
        }
    }

    private fun restoreHud() {
        val wasHidden = hudHiddenBeforeFreecam ?: return
        hudHiddenBeforeFreecam = null

        val hud = Minecraft.getInstance().gui.hud
        if (hud.isHidden != wasHidden) {
            hud.toggle()
        }
    }

    private fun reset() {
        val player = activePlayer
        val placeholder = placeholderInput
        if (player != null && placeholder != null && player.input === placeholder) {
            player.input = savedInput ?: KeyboardInput(Minecraft.getInstance().options)
        }

        val wasCaptured = captured
        restoreHud()
        activePlayer = null
        savedInput = null
        placeholderInput = null
        captured = false

        val minecraft = Minecraft.getInstance()
        if (wasCaptured && minecraft.level != null) {
            // Rebuild visibility sets again so normal occlusion culling resumes after freecam.
            minecraft.execute {
                if (minecraft.level != null) {
                    minecraft.levelExtractor.allChanged()
                }
            }
        }
    }
}
