package dev.wings.client.shared

import dev.wings.mixin.render.PlayerTabOverlayAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Player
import java.util.UUID

// Keeps track of how well the server is doing, and when players joined.
object ServerState {
    private const val SAMPLES = 21
    private const val SAME_CORRECTION = 50.0
    private val FOOTER_PING = Regex("(\\d+) ?ping", RegexOption.IGNORE_CASE)

    private val tickRates = ArrayDeque<Double>()
    private val joinTimes = HashMap<UUID, Long>()
    private val correctionTimer = Timer()
    private val answerTimer = Timer()
    private var lastTimePacket: Long? = null

    // Written by the network thread.
    @Volatile
    private var lastPacket = System.nanoTime()

    // 1 when the server runs at full speed, lower when it lags.
    val speed: Double
        get() = if (tickRates.isEmpty()) 1.0 else (tickRates.average() / 20.0).coerceAtLeast(0.05)

    internal fun reset() {
        tickRates.clear()
        joinTimes.clear()
        correctionTimer.clear()
        lastTimePacket = null
    }

    // Stretches a time by how much the server lags.
    fun scaled(milliseconds: Double): Double = milliseconds / speed

    // Some servers hide the ping and write it below the player list instead.
    fun ping(self: LocalPlayer): Int {
        val latency = self.connection.getPlayerInfo(self.uuid)?.latency ?: 0
        if (latency != 0) return latency
        val footer = (Minecraft.getInstance().gui.hud.getTabList() as PlayerTabOverlayAccessor).`wing$footer`() ?: return 0
        return FOOTER_PING.find(footer.string)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    // In milliseconds. Grows when the connection is gone.
    fun timeSinceLastPacket(): Double = (System.nanoTime() - lastPacket) / 1_000_000.0

    // How long the player has been on the server for as far as we know, in milliseconds.
    fun timeSinceJoin(player: Player): Long? = joinTimes[player.uuid]?.let { System.currentTimeMillis() - it }

    // Whether the server moved us back in the last few milliseconds.
    fun wasMovedBack(milliseconds: Double): Boolean = !correctionTimer.passed(milliseconds)

    internal fun startTick(self: LocalPlayer) {
        val players = self.connection.onlinePlayers.map { it.profile.id }.toSet()
        joinTimes.keys.retainAll(players)
        players.forEach { joinTimes.putIfAbsent(it, System.currentTimeMillis()) }
    }

    // Called by the mixin on the network thread.
    fun onReceive() {
        lastPacket = System.nanoTime()
    }

    // Called by the mixin. The server sends the time once every 20 ticks.
    fun onTimePacket() {
        val now = System.nanoTime()
        lastTimePacket?.let { last ->
            tickRates.addLast((20.0 * 1_000_000_000.0 / (now - last)).coerceIn(0.0, 20.0))
            if (tickRates.size > SAMPLES) tickRates.removeFirst()
        }
        lastTimePacket = now
    }

    // Called by the mixin. Several corrections right after each other count as one.
    fun onCorrection() {
        if (answerTimer.passed(SAME_CORRECTION)) correctionTimer.restart()
        answerTimer.restart()
    }
}
