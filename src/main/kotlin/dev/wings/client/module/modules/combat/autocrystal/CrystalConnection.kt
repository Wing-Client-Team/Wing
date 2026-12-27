package dev.wings.client.module.modules.combat

import dev.wings.mixin.PlayerTabOverlayAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Player
import java.util.UUID

// Keeps track of how well the server is doing.
object CrystalConnection {
    private const val SAMPLES = 21
    private const val CORRECTION_PAUSE = 200.0
    private const val SAME_CORRECTION = 50.0
    private val FOOTER_PING = Regex("(\\d+) ?ping", RegexOption.IGNORE_CASE)

    private val tickRates = ArrayDeque<Double>()
    private val joinTimes = HashMap<UUID, Long>()
    private val correctionTimer = CrystalTimer()
    private val answerTimer = CrystalTimer()
    private var lastTimePacket: Long? = null

    // 1 when the server runs at full speed, lower when it lags.
    private val speed: Double
        get() = if (tickRates.isEmpty()) 1.0 else (tickRates.average() / 20.0).coerceAtLeast(0.05)

    fun reset() {
        tickRates.clear()
        joinTimes.clear()
        correctionTimer.clear()
        lastTimePacket = null
    }

    fun tick(self: LocalPlayer) {
        val players = self.connection.onlinePlayers.map { it.profile.id }.toSet()
        joinTimes.keys.retainAll(players)
        players.forEach { joinTimes.putIfAbsent(it, System.currentTimeMillis()) }
    }

    // The server sends the time once every 20 ticks.
    fun onTimePacket() {
        val now = System.nanoTime()
        lastTimePacket?.let { last ->
            tickRates.addLast((20.0 * 1_000_000_000.0 / (now - last)).coerceIn(0.0, 20.0))
            if (tickRates.size > SAMPLES) tickRates.removeFirst()
        }
        lastTimePacket = now
    }

    // Several corrections right after each other count as one.
    fun onCorrection() {
        if (answerTimer.passed(SAME_CORRECTION)) correctionTimer.restart()
        answerTimer.restart()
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

    // Whether the server moved us back just now, or stopped answering our hits.
    fun isLagging(): Boolean {
        return !correctionTimer.passed(CORRECTION_PAUSE) || !CrystalState.stuckTimer.passed(scaled(500.0))
    }

    fun isSelfInvincible(self: LocalPlayer): Boolean {
        return CrystalTargeting.assumeInvincibility.value && CrystalTargeting.self.value &&
            self.tickCount / 20.0 < CrystalTargeting.timeout.value
    }

    fun isInvincible(self: LocalPlayer, target: Player): Boolean {
        if (!CrystalTargeting.assumeInvincibility.value || isSelfInvincible(self)) return false
        val joined = joinTimes[target.uuid] ?: return false
        return System.currentTimeMillis() - joined <= CrystalTargeting.timeout.value * 1000.0
    }
}
