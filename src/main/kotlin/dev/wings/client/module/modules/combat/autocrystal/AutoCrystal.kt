package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.module.modules.render.Freecam
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Items

object AutoCrystal : Module(
    name = "Auto Crystal",
    description = "Places and breaks end crystals around other players.",
    category = ModuleTags.COMBAT
) {
    private const val OBSIDIAN_COUNT = 8

    private var level: ClientLevel? = null

    init {
        subModule(CrystalPlace)
        subModule(CrystalBreak)
        subModule(CrystalRotate)
        subModule(CrystalFacePlace)
        subModule(CrystalExtrapolation)
        subModule(CrystalRender)
        subModule(CrystalPause)
        subModule(CrystalTargeting)
        subModule(CrystalMisc)
        CrystalRenderer.initialize()
        LevelRenderEvents.START_MAIN.register { onFrame() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            CrystalTargeting.forceSuicide.set(false)
            CrystalConnection.reset()
        }
    }

    override fun onEnable() = resetState()

    override fun onDisable() {
        Minecraft.getInstance().player?.let {
            CrystalBreaker.putSwordAway(it)
            CrystalSwap.goBack(it)
        }
        resetState()
    }

    // Called by the mixin every tick, after the player moved and before the server is told.
    fun beforeSend(self: LocalPlayer) {
        CrystalPackets.release(self)
        CrystalConnection.tick(self)
        if (!enabled) return
        val level = Minecraft.getInstance().level ?: return
        if (level !== this.level) {
            resetState()
            this.level = level
        }
        if (!self.isAlive && CrystalTargeting.forceSuicide.value) CrystalTargeting.forceSuicide.set(false)

        CrystalState.startTick()
        CrystalBreaker.startTick(self)
        CrystalRotation.startTick()
        CrystalSwap.tick(self)
        updateTarget(level, self)
        if (CrystalRotation.takeYield() || shouldPause(self)) return
        CrystalPackets.hold {
            CrystalBreaker.tick(level, self)
            CrystalPlacer.tick(level, self)
        }
        CrystalRotation.tick()
        if (!CrystalRotation.isTurning) CrystalPackets.release(self)
    }

    // Called by the mixin once the server knows where we look.
    fun afterSend(self: LocalPlayer) = CrystalPackets.release(self)

    private fun onFrame() {
        if (!enabled) return
        val self = Minecraft.getInstance().player ?: return
        val level = Minecraft.getInstance().level ?: return
        if (level !== this.level) return
        CrystalPrediction.update(level.players())
        CrystalSearch.update(level, self)
    }

    // Called by the mixin as soon as the server tells us about a new entity.
    fun onSpawn(entity: Entity) {
        if (!enabled) return
        val self = Minecraft.getInstance().player ?: return
        val level = Minecraft.getInstance().level ?: return
        if (level === this.level && !shouldPause(self)) CrystalBreaker.onSpawn(level, self, entity)
    }

    private fun updateTarget(level: ClientLevel, self: LocalPlayer) {
        if (!CrystalRules.isTarget(self, CrystalState.target)) {
            CrystalState.target = level.players()
                .filter { CrystalRules.isTarget(self, it) }
                .minByOrNull { self.distanceToSqr(it) }
        }
        CrystalState.obsidianOnTarget = CrystalState.target?.let { hasObsidianOn(level, it) } == true
    }

    // Players in a hole drop obsidian on themselves when their walls get blown up.
    private fun hasObsidianOn(level: ClientLevel, target: Player): Boolean {
        val upperBody = target.boundingBox.setMinY(target.boundingBox.center.y).inflate(0.5, 0.0, 0.5)
        return level.getEntitiesOfClass(ItemEntity::class.java, upperBody)
            .any { it.isAlive && it.item.`is`(Items.OBSIDIAN) && it.item.count >= OBSIDIAN_COUNT }
    }

    private fun shouldPause(self: LocalPlayer): Boolean {
        if (!self.isAlive || self.isSpectator || self.isSleeping || Freecam.isActive()) return true
        if (SpeedMine.isHoldingTool) return true
        if (!CrystalRules.isTarget(self, CrystalState.target)) return true
        if (AutoTotem.isSwitching) return true
        if (CrystalPause.eating.value && self.isUsingItem) return true
        val mining = Minecraft.getInstance().gameMode?.isDestroying == true || SpeedMine.isMining()
        if (CrystalPause.mining.value && mining) return true
        return !CrystalTargeting.forceSuicide.value && CrystalDamage.health(self) < CrystalPause.health.value
    }

    private fun resetState() {
        level = null
        CrystalSearch.cancel()
        CrystalState.reset()
        CrystalSwap.reset()
        CrystalRotation.reset()
        CrystalRenderer.reset()
        CrystalPrediction.reset()
        CrystalPackets.reset()
    }
}
