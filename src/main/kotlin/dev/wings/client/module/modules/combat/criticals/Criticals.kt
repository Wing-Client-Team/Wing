package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.Labeled
import dev.wings.client.shared.ServerMovement
import dev.wings.client.shared.Shared
import dev.wings.mixin.player.MultiPlayerGameModeAccessor
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundAttackPacket
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket
import net.minecraft.network.protocol.game.ServerboundPunchPacket
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity

enum class CriticalsMode(override val label: String) : Labeled {
    PACKET("Packet"), NCP("NCP"), GRIM("Grim"), ANARCHY("2b2t")
}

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

    private val ITEM_ACTIONS = setOf(
        ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, ServerboundPlayerActionPacket.Action.DROP_ITEM,
        ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS, ServerboundPlayerActionPacket.Action.STAB
    )

    // Not just "Mode", as the key bind already has a setting with that name and both are saved under their name.
    val mode = setting(
        EnumSetting(
            "Crit Mode", CriticalsMode.PACKET, CriticalsMode.entries,
            "How to fake the fall. Grim also works in the air. 2b2t only works while your feet are in a block."
        )
    )
    val pauseOnMove = setting(BooleanSetting("Pause On Move", false, "Do nothing while you walk."))
        .apply { visibleIf = { mode.value != CriticalsMode.ANARCHY } }

    // A hit of the player that is kept back until the server saw us fall.
    private var waitingTarget: Entity? = null

    // Whether the next movement packet is the one it waits for.
    private var isLastTick = false
    private var keepsPunch = false

    // Aura doesn't have to wait until we fall by ourselves then.
    val hitsWhileRising: Boolean
        get() = enabled && mode.value == CriticalsMode.GRIM

    init {
        Shared.onAfterSend(CriticalsMovement::afterSend)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            waitingTarget = null
            isLastTick = false
            keepsPunch = false
            CriticalsMovement.reset()
        }
    }

    // Called by the mixin when the player hits something. Returns true if the hit comes later.
    fun onAttack(self: LocalPlayer, target: Entity): Boolean {
        if (target !== waitingTarget) {
            sendWaiting(self)
            if (!canCrit(self, target)) return false
            // It has to be the item from right now, even if the player switches before the hit is sent.
            (Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor)?.`wing$ensureHasSentCarriedItem`()
            waitingTarget = target
        }
        keepsPunch = true
        return true
    }

    // Called by the mixin right after that. The punch goes out with the hit.
    fun takePunch(): Boolean = keepsPunch.also { keepsPunch = false }

    // Prepares the next movement packet for a hit right after it. Returns true if the hit has to wait for another tick.
    // Ask again in that tick.
    fun delays(self: LocalPlayer, target: Entity): Boolean {
        return canCrit(self, target) && !CriticalsMovement.prepare(self)
    }

    // For a hit that will be charged in the next tick, so it isn't late. Returns whether that needed this tick.
    fun prepareEarly(self: LocalPlayer, target: Entity): Boolean {
        return canCrit(self, target) && CriticalsMovement.prepareEarly(self)
    }

    // Called by the mixin every tick, before the server is told how we moved. Also runs when the module is off.
    fun beforeSend(self: LocalPlayer) {
        val target = waitingTarget ?: return
        isLastTick = !delays(self, target)
    }

    // Called by the mixin right after the server was told how we moved, before anything else is sent.
    fun afterSend(self: LocalPlayer) {
        if (isLastTick) sendWaiting(self)
    }

    // Called by the mixin for everything that is really sent. What makes the server forget how much a hit was charged,
    // or changes the item in our hand, may not overtake the hit. Then it isn't critical, but still a full one.
    fun beforePacket(packet: Packet<*>) {
        if (waitingTarget == null || !Minecraft.getInstance().isSameThread) return
        val overtakes = when (packet) {
            is ServerboundAttackPacket, is ServerboundPunchPacket, is ServerboundSetCarriedItemPacket,
            is ServerboundContainerClickPacket, is ServerboundSetCreativeModeSlotPacket,
            is ServerboundUseItemPacket -> true
            is ServerboundPlayerActionPacket -> packet.action in ITEM_ACTIONS
            else -> false
        }
        if (overtakes) Minecraft.getInstance().player?.let(::sendWaiting)
    }

    // Leaves out hits that can't be critical anyway, so they are not late for nothing.
    private fun canCrit(self: LocalPlayer, target: Entity): Boolean {
        if (!enabled || target !is LivingEntity || !target.isAlive || target.level() !== self.level()) return false
        if (self.getAttackStrengthScale(CHARGE_OFFSET) <= MIN_CHARGE) return false
        if (self.isPassenger || self.isInWater || self.onClimbable() || self.isMobilityRestricted) return false
        return CriticalsMovement.canFall(self)
    }

    private fun sendWaiting(self: LocalPlayer) {
        val target = waitingTarget ?: return
        val isCritical = isLastTick && ServerMovement.wasChanged
        waitingTarget = null
        isLastTick = false
        val isHere = target.isAlive && target.level() === self.level() && self.isAlive
        if (!isHere || !self.isWithinAttackRange(self.mainHandItem, target.boundingBox, REACH_TOLERANCE)) return
        if (isCritical) hitWithoutSprinting(self, target) else hit(self, target)
        // The server forgets how much the hit was charged when it sees this, so it has to come last.
        self.connection.send(ServerboundPunchPacket.INSTANCE)
    }

    // The game slows us down for a sprinting hit. The server doesn't see one, so our side shouldn't either.
    private fun hitWithoutSprinting(self: LocalPlayer, target: Entity) = ServerMovement.withoutSprinting(self) {
        val sprints = self.isSprinting
        self.isSprinting = false
        hit(self, target)
        self.isSprinting = sprints
    }

    // Like the game does it, but without telling the server about a new item first.
    private fun hit(self: LocalPlayer, target: Entity) {
        self.connection.send(ServerboundAttackPacket(target.id))
        self.attack(target)
        self.resetAttackStrengthTicker()
    }
}
