package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity

object Aura : Module(
    name = "Aura",
    description = "Attacks players and mobs near you.",
    category = ModuleTags.COMBAT
) {
    val sorting = setting(
        EnumSetting(
            "Sorting", AuraSorting.DISTANCE, AuraSorting.entries,
            "Who to attack first: the closest, the one you look at, or the weakest."
        )
    )
    val fov = setting(NumberSetting("Fov", 180.0, 1.0, 180.0, 1.0, "°", "How far from your view a target can be."))
    val delay = setting(NumberSetting("Delay", 1.0, 0.0, 1.0, 0.05, "", "How much a hit has to be charged. 1 is full."))
    val range = setting(NumberSetting("Range", 6.0, 1.0, 6.5, 0.1, "b", "How far away to hit."))
    val wallRange = setting(NumberSetting("Wall Range", 6.0, 0.0, 6.5, 0.1, "b", "How far away to hit through walls."))
    val tpsSync = setting(BooleanSetting("TPS Sync", false, "Hit slower when the server lags."))
    val pauseBaritone = setting(BooleanSetting("Pause Baritone", false, "Stop Baritone while there is a target."))
        .apply { visibleIf = { AuraBaritone.isInstalled } }

    var target: Entity? = null
        private set

    // How many ticks we have been on the ground.
    var groundTicks = 0
        private set

    // Whether something else, like Auto Crystal, already attacked this tick. We share one attack per tick.
    private var hasAttacked = false

    init {
        subModule(AuraRotate)
        subModule(AuraRender)
        subModule(AuraWeapons)
        subModule(AuraTargets)
        AuraRenderer.initialize()
    }

    override fun onEnable() = resetState()

    override fun onDisable() {
        Minecraft.getInstance().player?.let { AuraAttack.swapBack(it) }
        resetState()
    }

    // Called by the mixin every tick, instead of telling the server how we moved. Also runs while riding.
    fun onSend(self: LocalPlayer, send: Runnable) {
        val yaw = self.yRot
        val pitch = self.xRot
        val action = if (enabled && self.connection.hasClientLoaded()) tick(self) else null
        send.run()
        if (target != null) {
            self.yRot = yaw
            self.xRot = pitch
        }

        // The server has to see us turn and fall before we hit, or the hit isn't critical.
        // Switching items has to wait too, as Auto Crystal may have switched in packets it only sends now.
        action?.invoke()
        hasAttacked = false
        groundTicks = if (self.onGround()) groundTicks + 1 else 0
    }

    // Called by the mixin. Mining only punches, so that doesn't count.
    fun onAttack() {
        hasAttacked = true
    }

    // Returns what to do once the server knows how we moved.
    private fun tick(self: LocalPlayer): (() -> Unit)? {
        val hasSearched = updateTarget(self)
        val target = target
        AuraBaritone.setPaused(pauseBaritone.value && target != null)
        if (target == null) return if (hasSearched) ({ AuraAttack.swapBack(self) }) else null

        if (AuraRotate.enabled && AuraRotate.limit.value * delay.value <= AuraAttack.charge(self)) {
            AuraTargeting.rotationTo(self, target)?.let { (yaw, pitch) ->
                // Take the short way round instead of jumping by a full turn.
                self.yRot += Mth.wrapDegrees(yaw - self.yRot)
                self.xRot = pitch
            }
        }
        val hit = AuraAttack.prepare(self, target)
        return {
            AuraAttack.drawSwordAgainstWeakness(self, target)
            if (!hasAttacked && hit != null) {
                // Auto Crystal may have turned us somewhere else, so ask it for the next tick instead of missing.
                if (AuraRotate.enabled && !CrystalRotation.sawLookAt(self, target.boundingBox)) {
                    CrystalRotation.yieldNextTick()
                } else {
                    hit()
                }
            }
        }
    }

    // Returns false if we didn't even look for one.
    private fun updateTarget(self: LocalPlayer): Boolean {
        val gone = target?.let { !it.isAlive || it.level() !== self.level() } == true
        val unarmed = AuraWeapons.weapon.value == AuraWeapon.REQUIRE && !AuraAttack.isWeapon(self, self.mainHandItem)
        if (gone || unarmed || !self.isAlive || self.isSpectator) {
            target = null
            return false
        }
        target = AuraTargeting.find(self)
        return true
    }

    private fun resetState() {
        target = null
        hasAttacked = false
        AuraAttack.reset()
        AuraRenderer.reset()
        AuraBaritone.setPaused(false)
    }
}
