package dev.wings.client.module.modules.player

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BlockListSetting
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.NumberSetting
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.Vec3

object SpeedMine : Module(
    name = "Speed Mine",
    description = "Click a block once to mine it. Lets you do other things meanwhile.",
    category = ModuleTags.PLAYER
) {
    private const val RETRY_TICKS = 2
    private const val JUST_BROKEN = 100.0

    // Auto Crystal plans this far ahead.
    private const val TICKS_AHEAD = 2.5f

    private val filter = setting(
        EnumSetting(
            "Blocks", MineFilter.ANY, MineFilter.entries,
            "Whitelist: only blocks on the list. Blacklist: all other blocks."
        )
    )
    val blocks = setting(BlockListSetting("Block List", "Blocks for Whitelist and Blacklist."))
        .apply { visibleIf = { filter.value != MineFilter.ANY } }
    val damage = setting(
        NumberSetting(
            "Damage", 1.0, 0.7, 1.0, 0.01, "", "Break the block once this much is mined. Most servers allow 0.7."
        )
    )
    val range = setting(NumberSetting("Range", 5.2, 1.0, 6.0, 0.1, "b", "How far away you can mine."))
    val extraBreak = setting(BooleanSetting("Extra Break", false, "Mine two blocks at once."))
    val queue = setting(
        BooleanSetting(
            "Queue", false, "Click more blocks while mining to mine them next. Click one again to remove it."
        )
    )
    val tpsSync = setting(BooleanSetting("TPS Sync", true, "Mine slower when the server lags."))
    val swing = setting(BooleanSetting("Swing", true, "Swing your hand when you start and finish."))

    private var level: ClientLevel? = null
    private var self: LocalPlayer? = null

    init {
        subModule(MineRebreakGroup)
        subModule(MineSwapGroup)
        subModule(MineRotateGroup)
        subModule(MineRenderGroup)
        SpeedMineRenderer.initialize()
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ -> SpeedMineState.ownShulkers.clear() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            clear()
            SpeedMineState.ownShulkers.clear()
        }
    }

    // What Auto Crystal needs to know.
    val target: BlockPos?
        get() = if (enabled) SpeedMineState.target?.pos else null

    // While true, other modules shouldn't switch items.
    val isHoldingTool: Boolean
        get() = enabled && SpeedMineBreaker.isHoldingTool

    // Whether selecting another slot makes us start over.
    val losesProgressOnSwitch: Boolean
        get() = MineSwapGroup.usesInventory && MineSwapGroup.swapReset.value

    fun isMining(): Boolean {
        val self = Minecraft.getInstance().player ?: return false
        val level = Minecraft.getInstance().level ?: return false
        return target?.let { SpeedMineTools.canBreak(level, self, it) } == true
    }

    fun isAlmostDone(): Boolean {
        val progress = SpeedMineState.target?.progress ?: return false
        return progress + SpeedMineState.perTick * TICKS_AHEAD >= damage.value.toFloat() && isMining()
    }

    fun isBreaking(): Boolean = enabled && !SpeedMineState.breakTimer.passed(JUST_BROKEN)

    // The server may have removed this block already, even if we still see it.
    fun hasJustBroken(pos: BlockPos): Boolean = enabled && SpeedMineBreaker.hasJustBroken(pos)

    // Until the server answers, we can't use this block. If it's still there, the answer says so.
    fun mayBeGone(pos: BlockPos): Boolean {
        val self = Minecraft.getInstance().player ?: return false
        return enabled && SpeedMineBreaker.mayBeGone(self, pos)
    }

    // Only matters while mining. Otherwise the next click on a block would be ignored.
    fun onCrystalSwitch() {
        if (enabled && losesProgressOnSwitch && SpeedMineState.target != null) SpeedMineState.crystalSwitched = true
    }

    fun accepts(block: Block): Boolean = when (filter.value) {
        MineFilter.ANY -> true
        MineFilter.WHITELIST -> block in blocks.value
        MineFilter.BLACKLIST -> block !in blocks.value
    }

    override fun onEnable() = clear()

    // Otherwise the server would keep mining, and we would keep holding the tool.
    override fun onDisable() {
        val self = Minecraft.getInstance().player
        val level = Minecraft.getInstance().level
        if (self != null && level != null && level === this.level && self === this.self) {
            SpeedMineBreaker.letGoOfTool()
            SpeedMineActions.reset(level, self)
            if (SpeedMineState.returnSlot != -1 && MineSwapGroup.swapBack.value) {
                SpeedMineActions.hold(self, SpeedMineState.returnSlot)
            }
        }
        clear()
    }

    // Called by the mixin. Returns true if the game shouldn't handle the click.
    fun onClick(pos: BlockPos): Boolean {
        if (!enabled) return false
        val self = Minecraft.getInstance().player ?: return false
        val level = Minecraft.getInstance().level ?: return false
        enter(level, self)
        return SpeedMineClick.click(level, self, pos)
    }

    // Called by the mixin every tick, after the player moved and before the server is told.
    fun beforeMove(self: LocalPlayer) {
        val level = Minecraft.getInstance().level
        if (!enabled || level == null) return
        enter(level, self)
        SpeedMineTasks.startTick()
        SpeedMineBreaker.startTick()
        val target = SpeedMineState.target
        if (target != null && self.eyePosition.distanceTo(Vec3.atCenterOf(target.pos)) > range.value) {
            SpeedMineActions.forget(level, self)
        }
        SpeedMineBreaker.tick(level, self)
        SpeedMineQueue.tick(level, self)
    }

    // Called by the mixin after the server was told where we are and where we look.
    fun afterMove(self: LocalPlayer) {
        if (!enabled) return
        SpeedMineTasks.endTick()
    }

    // Called at the end of the tick.
    override fun onTick() {
        val self = Minecraft.getInstance().player ?: return
        val level = Minecraft.getInstance().level ?: return
        if (enabled && level === this.level && self === this.self) SpeedMineProgress.tick(level, self)
    }

    // Called by the mixin when the server is told that we hold another slot.
    fun onSlotChange() {
        val level = level ?: return
        val self = self ?: return
        if (!enabled || !losesProgressOnSwitch) return
        SpeedMineState.isCounting = false
        SpeedMineState.target?.let {
            it.progress = 0f
            it.lastProgress = 0f
        }
        SpeedMineTasks.later(RETRY_TICKS) { startAgain(level, self) }
    }

    private fun startAgain(level: ClientLevel, self: LocalPlayer) {
        SpeedMineState.isCounting = true
        val pos = SpeedMineState.target?.pos
        // Otherwise the next click on a block would be ignored.
        if (pos == null || !SpeedMineTools.canBreak(level, self, pos)) SpeedMineState.crystalSwitched = false
        if (pos == null) return
        if (swing.value) SpeedMineActions.sendSwing(self)
        if (SpeedMineTools.canBreak(level, self, pos)) {
            SpeedMineActions.reset(level, self)
            SpeedMineClick.click(level, self, pos, forced = true)
        } else if (MineRebreakGroup.mode.value == MineRebreak.FAST) {
            SpeedMineActions.send(level, Action.START_DESTROY_BLOCK, pos, SpeedMineActions.face(level, self, pos))
            SpeedMineState.groundHistory.clear()
        }
    }

    // Changing worlds and respawning both create a new player. The server has forgotten our blocks by then.
    private fun enter(level: ClientLevel, self: LocalPlayer) {
        if (level === this.level && self === this.self) return
        clear()
        this.level = level
        this.self = self
    }

    private fun clear() {
        level = null
        self = null
        SpeedMineTasks.clear()
        SpeedMineBreaker.clear()
        SpeedMineState.clear()
        SpeedMineRenderer.clear()
    }
}
