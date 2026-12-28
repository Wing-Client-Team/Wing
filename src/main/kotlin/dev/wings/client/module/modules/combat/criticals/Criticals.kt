package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.shared.ServerMovement
import dev.wings.client.shared.Shared
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity

// The names are what the settings show.
enum class CriticalsMode { PACKET, NCP, GRIM, `2B2T` }

object Criticals : Module(
    name = "Criticals",
    description = "Makes your hits critical, without jumping.",
    category = ModuleTags.COMBAT
) {
    // The server only makes hits critical that are charged more than this.
    private const val MIN_CHARGE = 0.9f
    private const val CHARGE_OFFSET = 0.5f

    // How much further away than usual the server lets us hit.
    private const val REACH_TOLERANCE = 3.0

    // Not just "Mode", as the key bind already has a setting with that name and both are saved under their name.
    val mode = setting(
        EnumSetting(
            "Crit Mode", CriticalsMode.PACKET, CriticalsMode.entries,
            "How to fake the fall. Grim also works in the air. 2b2t only works while your feet are in a block."
        )
    )
    val pauseOnMove = setting(BooleanSetting("Pause On Move", false, "Do nothing while you walk."))
        .apply { visibleIf = { mode.value != CriticalsMode.`2B2T` } }

    // A hit of the player that is kept back until the server saw us fall.
    private var waitingTarget: Entity? = null
    private var isHitting = false

    // Aura doesn't have to wait until we fall by ourselves then.
    val hitsWhileRising: Boolean
        get() = enabled && mode.value == CriticalsMode.GRIM

    val isWaiting: Boolean
        get() = waitingTarget != null

    init {
        Shared.onAfterSend { CriticalsMovement.afterSend() }
    }

    // Called by the mixin when the player hits something. Returns true if the hit comes later.
    fun onAttack(self: LocalPlayer, target: Entity): Boolean {
        if (isHitting) return false
        if (isWaiting) return true
        if (!canCrit(self, target)) return false
        waitingTarget = target
        return true
    }

    // Prepares the next movement packet for a hit right after it. Returns true if the hit has to wait for another tick.
    // Ask again in that tick.
    fun delays(self: LocalPlayer, target: Entity): Boolean {
        return canCrit(self, target) && !CriticalsMovement.prepare(self)
    }

    // Called by the mixin every tick, before the server is told how we moved. Also runs when the module is off.
    fun beforeSend(self: LocalPlayer) {
        val target = waitingTarget ?: return
        if (delays(self, target)) return
        waitingTarget = null
        ServerMovement.afterSending { hit(self, target) }
    }

    // Leaves out hits that can't be critical anyway, so they are not late for nothing.
    private fun canCrit(self: LocalPlayer, target: Entity): Boolean {
        if (!enabled || target !is LivingEntity || !target.isAlive || target.level() !== self.level()) return false
        if (self.getAttackStrengthScale(CHARGE_OFFSET) <= MIN_CHARGE) return false
        if (self.isPassenger || self.isInWater || self.onClimbable() || self.isMobilityRestricted) return false
        return CriticalsMovement.canFall(self)
    }

    private fun hit(self: LocalPlayer, target: Entity) {
        val isHere = target.isAlive && target.level() === self.level() && self.isAlive
        if (!isHere || !self.isWithinAttackRange(self.mainHandItem, target.boundingBox, REACH_TOLERANCE)) return
        isHitting = true
        try {
            if (ServerMovement.wasChanged) hitWithoutSprinting(self, target) else attack(self, target)
        } finally {
            isHitting = false
        }
        // The server forgets how much the hit was charged when it sees this, so it has to come last.
        self.connection.send(ServerboundPunchPacket.INSTANCE)
    }

    // The game slows us down for a sprinting hit. The server doesn't see one, so our side shouldn't either.
    private fun hitWithoutSprinting(self: LocalPlayer, target: Entity) = ServerMovement.withoutSprinting(self) {
        val sprints = self.isSprinting
        self.isSprinting = false
        attack(self, target)
        self.isSprinting = sprints
    }

    private fun attack(self: LocalPlayer, target: Entity) {
        Minecraft.getInstance().gameMode?.attack(self, target)
    }
}
