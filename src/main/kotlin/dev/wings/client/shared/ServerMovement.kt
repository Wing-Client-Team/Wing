package dev.wings.client.shared

import dev.wings.mixin.player.LocalPlayerAccessor
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket

// What the server knows about our movement, and ways to tell it something else.
// It disconnects us for more than one packet with a position per tick, so never send extra ones. Change the normal one.
object ServerMovement {
    // The game sends the position anyway once this many ticks have passed without one.
    private const val REMINDER = 20

    private class Change(val y: Double, val onGround: Boolean)

    private var change: Change? = null
    private var needsRealPosition = false
    private val afterSending = mutableListOf<() -> Unit>()

    // The height the server was last told, or null if it doesn't know one yet.
    var lastY: Double? = null
        private set

    var lastOnGround = true
        private set

    // Whether the last movement packet carried a height of ours. Useful in afterSending.
    var wasChanged = false
        private set

    // Makes the next movement packet carry this height and always a position. The packet after it tells the truth again.
    // Ask before that packet is sent. Doesn't work while riding.
    fun change(y: Double, onGround: Boolean) {
        change = Change(y, onGround)
    }

    // Runs right after the next movement packet, once held packets are sent too.
    fun afterSending(action: () -> Unit) {
        afterSending += action
    }

    // Sprinting hits are never critical, so the server has to think that we stopped for a moment.
    fun withoutSprinting(self: LocalPlayer, action: () -> Unit) {
        val sprints = self.isSprinting
        if (sprints) sendSprinting(self, false)
        action()
        if (sprints) sendSprinting(self, true)
    }

    // Skips what the server already knows.
    private fun sendSprinting(self: LocalPlayer, sprinting: Boolean) {
        val known = self as LocalPlayerAccessor
        if (known.`wing$wasSprinting`() == sprinting) return
        val action = if (sprinting) {
            ServerboundPlayerCommandPacket.Action.START_SPRINTING
        } else {
            ServerboundPlayerCommandPacket.Action.STOP_SPRINTING
        }
        self.connection.send(ServerboundPlayerCommandPacket(self, action))
        known.`wing$setWasSprinting`(sprinting)
    }

    internal fun reset() {
        change = null
        needsRealPosition = false
        afterSending.clear()
        lastY = null
        lastOnGround = true
        wasChanged = false
    }

    internal fun beforeSend(self: LocalPlayer) {
        wasChanged = false
        if (change != null || needsRealPosition) (self as LocalPlayerAccessor).`wing$setPositionReminder`(REMINDER)
    }

    internal fun afterSend() {
        change = null
        val actions = afterSending.toList()
        afterSending.clear()
        actions.forEach { it() }
    }

    // Called by the mixin for the normal movement packet.
    fun adjust(self: LocalPlayer, packet: ServerboundMovePlayerPacket): ServerboundMovePlayerPacket {
        if (!packet.hasPosition()) return packet
        needsRealPosition = false
        val change = change ?: return packet
        needsRealPosition = true
        wasChanged = true
        val x = packet.getX(self.x)
        val z = packet.getZ(self.z)
        val collides = packet.horizontalCollision()
        return if (packet.hasRotation()) {
            ServerboundMovePlayerPacket.PosRot(
                x, change.y, z, packet.getYRot(self.yRot), packet.getXRot(self.xRot), change.onGround, collides
            )
        } else {
            ServerboundMovePlayerPacket.Pos(x, change.y, z, change.onGround, collides)
        }
    }

    // Called by the mixin for everything that is really sent.
    fun onSent(packet: Packet<*>) {
        if (packet is ServerboundMovePlayerPacket) {
            if (packet.hasPosition()) lastY = packet.getY(0.0)
            lastOnGround = packet.isOnGround
        } else if (packet is ServerboundAcceptTeleportationPacket) {
            lastY = packet.y()
        }
    }
}
