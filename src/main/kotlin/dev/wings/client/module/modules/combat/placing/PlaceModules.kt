package dev.wings.client.module.modules.combat

import dev.wings.client.module.modules.player.SpeedMine
import dev.wings.client.shared.HiddenScreens
import dev.wings.client.shared.Shared
import dev.wings.client.shared.Timer
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3

// Tells all modules that place blocks what happens. Called by the mixins.
object PlaceModules {
    private const val JUST_MOVED = 100.0
    private const val RUBBER_BAND_DISTANCE = 1.0
    private const val LIFT = 0.5
    private const val NEARBY = 8.0

    private val modules = mutableListOf<PlaceModule>()
    private val moveTimer = Timer()

    // The slot when the server was last told where we are.
    var slotLastTick = -1
        private set

    // Whether the server moved us just now.
    val justMoved: Boolean
        get() = !moveTimer.passed(JUST_MOVED)

    private val active: List<PlaceModule>
        get() = modules.filter { it.enabled }

    init {
        Shared.onAfterSend { slotLastTick = it.inventory.selectedSlot }
    }

    fun add(module: PlaceModule) {
        modules += module
    }

    // Other modules that use the main hand right now.
    fun isHandBusy(): Boolean = AutoTotem.isSwitching || SpeedMine.isHoldingTool

    // Every tick, after the player moved and before the server is told.
    fun beforeSend(self: LocalPlayer) {
        val level = Minecraft.getInstance().level ?: return
        active.forEach { it.tick(level, self) }
    }

    // How far up a move really went.
    fun onMove(height: Double) {
        if (height > LIFT) active.filter { it.autoDisable.jump.value }.forEach { it.setEnabled(false) }
    }

    // Once the client knows about the entity, but before the next tick.
    fun onSpawn(level: ClientLevel, entity: Entity) {
        val self = Minecraft.getInstance().player ?: return
        if (entity is EndCrystal) active.forEach { it.onCrystal(level, self, entity) }
    }

    // Broken: blocks that were still there before.
    fun onBlockUpdate(level: ClientLevel, broken: List<BlockPos>) {
        val self = Minecraft.getInstance().player ?: return
        val isNear = broken.any { it.closerToCenterThan(self.position(), NEARBY) }
        active.forEach { it.onBlockUpdate(level, self, isNear) }
    }

    fun onMovedByServer(self: LocalPlayer, from: Vec3) {
        moveTimer.restart()
        val isFar = self.position().distanceTo(from) >= RUBBER_BAND_DISTANCE
        for (module in active) {
            module.groundY = self.y
            if (isFar && module.autoDisable.rubberBand.value) module.setEnabled(false)
        }
    }

    // Also happens when going to another dimension.
    fun onRespawn() {
        HiddenScreens.forget()
        active.forEach { it.setEnabled(false) }
    }

    fun onEat(self: LocalPlayer) {
        if (!self.useItem.`is`(Items.CHORUS_FRUIT) || self.isShiftKeyDown) return
        active.forEach { it.onChorus() }
    }

    // For modules that throw a pearl.
    fun onPearl() = active.filter { it.autoDisable.pearl.value }.forEach { it.setEnabled(false) }

    // A click on something like a chest may open it. Returns true if the screen should not be shown.
    fun closeScreen(self: LocalPlayer, packet: ClientboundOpenScreenPacket): Boolean {
        HiddenScreens.forget()
        if (active.none { it.hasJustPlaced }) return false
        HiddenScreens.close(self, packet)
        return true
    }
}
