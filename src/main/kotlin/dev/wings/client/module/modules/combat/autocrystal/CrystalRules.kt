package dev.wings.client.module.modules.combat

import dev.wings.client.shared.Friends
import dev.wings.client.shared.Players
import dev.wings.client.shared.ServerState
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Blocks

enum class CrystalUse { PLACE, HIT }

// What a crystal would do to its target.
enum class CrystalOutcome {
    HURT,
    POP,
    KILL;

    val isLethal: Boolean
        get() = this != HURT
}

// Decides who to attack and which explosions are worth it.
object CrystalRules {
    private const val FACE_PLACE_DAMAGE = 0.6f
    private const val OBSIDIAN_DAMAGE = 0.1f
    private const val MINING_PLACE_DAMAGE = 5f
    private const val MINING_HIT_DAMAGE = 3f
    private const val UNLIMITED = 999f
    private const val CORRECTION_PAUSE = 200.0
    private const val STUCK_PAUSE = 500.0

    fun isTarget(self: LocalPlayer, player: Player?): Boolean {
        if (player == null) return false
        if (CrystalTargeting.forceSuicide.value) return player === self
        return player !== self && player.isAlive && player.id !in CrystalState.deadIds && !player.isSpectator && !player.isCreative &&
            !Friends.isFriend(player) && !Players.isTeammate(self, player) &&
            self.distanceTo(player) <= CrystalTargeting.targetRange.value
    }

    fun isSelfInvincible(self: LocalPlayer): Boolean {
        return CrystalTargeting.assumeInvincibility.value && CrystalTargeting.self.value &&
            self.tickCount / 20.0 < CrystalTargeting.timeout.value
    }

    fun isInvincible(self: LocalPlayer, target: Player): Boolean {
        if (!CrystalTargeting.assumeInvincibility.value || isSelfInvincible(self)) return false
        return (ServerState.timeSinceJoin(target) ?: return false) <= CrystalTargeting.timeout.value * 1000.0
    }

    // Whether the server moved us back just now, or stopped answering our hits.
    fun isLagging(): Boolean {
        return ServerState.wasMovedBack(CORRECTION_PAUSE) ||
            !CrystalState.stuckTimer.passed(ServerState.scaled(STUCK_PAUSE))
    }

    fun outcome(target: Player, damage: Float): CrystalOutcome = when {
        damage < Players.health(target) -> CrystalOutcome.HURT
        Players.hasTotem(target) -> CrystalOutcome.POP
        else -> CrystalOutcome.KILL
    }

    fun minDamage(self: LocalPlayer, target: Player, use: CrystalUse): Float {
        val health = Players.health(target)
        val wanted = when {
            CrystalState.obsidianOnTarget -> OBSIDIAN_DAMAGE
            CrystalFacePlace.enabled && isWeak(target) -> FACE_PLACE_DAMAGE
            self.level().getBlockState(self.blockPosition()).`is`(Blocks.NETHER_PORTAL) -> FACE_PLACE_DAMAGE
            use == CrystalUse.PLACE -> placeDamage(health)
            CrystalMining.isActive() -> MINING_HIT_DAMAGE
            else -> CrystalBreak.minDamage.value.toFloat()
        }
        return minOf(wanted, health)
    }

    private fun placeDamage(health: Float): Float {
        val minimum = CrystalPlace.minDamage.value
        val wanted = if (minimum >= CrystalPlace.LETHAL) health else minimum.toFloat()
        return if (CrystalMining.isActive()) minOf(wanted, MINING_PLACE_DAMAGE) else wanted
    }

    // Whether the explosion hurts us too much for what it does to the target.
    fun isDangerous(self: LocalPlayer, target: Player, selfDamage: Float, damage: Float, use: CrystalUse): Boolean {
        if (CrystalTargeting.forceSuicide.value) return false
        val invincible = isSelfInvincible(self)
        val own = if (invincible) 0f else selfDamage
        val kills = outcome(target, damage) == CrystalOutcome.KILL

        // Trading our totem for a kill is fine.
        val dies = own >= Players.health(self) && !(kills && Players.hasTotem(self))
        if (dies && CrystalBreak.antiSuicide.value) return true
        if (kills) return false
        if (use == CrystalUse.PLACE && own > 0f && damage / own < CrystalPlace.damageRatio.value) return true

        val limit = when {
            invincible -> UNLIMITED
            use == CrystalUse.PLACE -> CrystalPlace.maxSelf.value.toFloat()
            else -> CrystalBreak.maxSelf.value.toFloat()
        }
        return damage < Players.health(target) && (damage < minDamage(self, target, use) || own > limit)
    }

    fun isBalanced(target: Player, selfDamage: Float, damage: Float): Boolean {
        return !CrystalBreak.balance.value || damage > selfDamage || CrystalTargeting.forceSuicide.value ||
            outcome(target, damage).isLethal
    }

    private fun isWeak(target: Player): Boolean {
        return Players.health(target) <= CrystalFacePlace.health.value ||
            Players.armor(target).any { stack ->
                stack.isDamageableItem &&
                    (stack.maxDamage - stack.damageValue) * 100.0 / stack.maxDamage <= CrystalFacePlace.armor.value
            }
    }
}
