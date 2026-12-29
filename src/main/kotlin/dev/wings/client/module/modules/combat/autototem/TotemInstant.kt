package dev.wings.client.module.modules.combat

import dev.wings.client.shared.Timer
import net.minecraft.network.Connection
import net.minecraft.network.protocol.Packet
import net.minecraft.world.entity.EntityEvent
import java.util.concurrent.atomic.AtomicReference

// Sends the next totem from the network thread, the moment a pop is read, instead of a frame later.
// The client thread fills one variable. The network thread only sends what is in it and marks it sent.
object TotemInstant {
    private const val GIVE_UP = 1000.0

    class Click(
        val selfId: Int,
        val connection: Connection,
        val packets: List<Packet<*>>,
        val containerId: Int,
        val slot: Int
    )

    private class State(val click: Click, val sentFor: Timer? = null)

    private val state = AtomicReference<State?>()

    // Leaves a sent click in place until the client thread has seen the pop.
    fun offer(click: Click?) {
        val current = state.get()
        if (current?.sentFor != null) return
        state.compareAndSet(current, click?.let { State(it) })
    }

    // Call before clicking ourselves. False if a totem was just sent, so we must not click.
    fun withdraw(): Boolean {
        val current = state.get() ?: return true
        return current.sentFor == null && state.compareAndSet(current, null)
    }

    // The click that was sent for the pop being handled, if any.
    fun take(): Click? = state.getAndSet(null)?.takeIf { it.sentFor != null }?.click

    fun isWaiting(): Boolean {
        val current = state.get() ?: return false
        val sentFor = current.sentFor ?: return false
        if (!sentFor.passed(GIVE_UP)) return true
        state.compareAndSet(current, null)
        return false
    }

    // Takes back a click that has not been sent. A sent one stays until its pop is handled.
    fun drop() {
        withdraw()
    }

    // Network thread. Must not touch anything but the variable and the connection.
    fun onEvent(entityId: Int, event: Byte) {
        if (event != EntityEvent.PROTECTED_FROM_DEATH) return
        val current = state.get() ?: return
        if (current.sentFor != null || current.click.selfId != entityId) return
        val sent = State(current.click, Timer().apply { restart() })
        if (state.compareAndSet(current, sent)) current.click.packets.forEach(current.click.connection::send)
    }
}
