package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.combat.CrystalBlocks
import dev.wings.client.module.modules.combat.CrystalConnection
import dev.wings.client.module.modules.combat.CrystalDamage
import dev.wings.client.module.modules.combat.CrystalMining
import dev.wings.client.module.modules.combat.CrystalPackets
import dev.wings.client.module.modules.combat.CrystalRotation
import dev.wings.client.module.modules.combat.CrystalSwap
import dev.wings.client.module.modules.combat.CrystalTimer
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

// Breaks blocks as soon as they are mined.
object SpeedMineBreaker {
    private const val HOLD_TICKS = 3
    private const val RETRY_TICKS = 2
    private const val TOTEM_HEALTH = 4f
    private const val CRYSTAL_WAIT = 1000.0
    private const val JUST_BROKEN = 150.0

    // While this is set, we hold the tool until the server has noticed it.
    private var letGo: (() -> Boolean)? = null

    private var isLooking = false
    private var brokenPos: BlockPos? = null
    private val brokenTimer = CrystalTimer()
    private var swapId = 0

    val isHoldingTool: Boolean
        get() = letGo != null

    fun hasJustBroken(pos: BlockPos): Boolean {
        return pos == brokenPos && !brokenTimer.passed(JUST_BROKEN)
    }

    fun clear() {
        letGo = null
        brokenPos = null
    }

    fun letGoOfTool() {
        val action = letGo ?: return
        if (action()) {
            letGo = null
        } else {
            // We can't move items while a chest is open.
            SpeedMineTasks.later(0) { if (letGo === action) letGoOfTool() }
        }
    }

    // Runs every tick, after the player moved and before the server is told.
    fun tick(level: ClientLevel, self: LocalPlayer) {
        if (isHoldingTool || finishSecond(level, self)) return
        if (goBack(level, self)) return
        if (SpeedMineReply.isOverdue(level, self)) {
            startOver(level, self)
            return
        }
        val target = SpeedMineState.target ?: return
        if (self.isSpectator || self.isCreative || !SpeedMineTools.canBreak(level, self, target.pos)) return

        if (shouldLook(self, target)) lookAt(level, self, target.pos)
        if (target.progress < SpeedMine.damage.value.toFloat()) return
        val delay = MineRebreakGroup.instantDelay.value * 1000.0
        if (MineRebreakGroup.isInstant && !SpeedMineState.instantTimer.passed(delay)) return
        if (MineRebreakGroup.assistant.value && isWaitingForCrystal(level, self, target.pos)) return
        onceLooking { breakTarget(level, self, target) }
    }

    // The server has to know that we look at a block before we break it.
    private fun onceLooking(action: () -> Unit) {
        if (isLooking) CrystalPackets.hold(action) else action()
    }

    fun startTick() {
        isLooking = false
    }

    // The server breaks this block itself. We only have to hold the right tool at that moment.
    private fun finishSecond(level: ClientLevel, self: LocalPlayer): Boolean {
        val second = SpeedMineState.second ?: return false
        if (second.pos == SpeedMineState.target?.pos || second.progress < 1f) return false
        if (CrystalDamage.health(self) <= TOTEM_HEALTH && self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING)) return false

        lookAt(level, self, second.pos)
        onceLooking {
            val slot = SpeedMineTools.fastestSlot(self, level.getBlockState(second.pos))
            val putBack = holdForServer(self, slot)
            if (putBack != null) {
                SpeedMineState.breakTimer.restart()
                SpeedMineState.second = null
                keepTool(putBack)
            }
        }
        return true
    }

    // Same as SpeedMineActions.hold, but the player doesn't see the slot change.
    private fun holdForServer(self: LocalPlayer, slot: Int): (() -> Boolean)? {
        val hand = self.inventory.selectedSlot
        if (slot == hand || MineSwapGroup.usesInventory) return SpeedMineActions.hold(self, slot)
        CrystalSwap.noticeSwitch()
        self.connection.send(ServerboundSetCarriedItemPacket(slot))
        return {
            self.connection.send(ServerboundSetCarriedItemPacket(hand))
            CrystalSwap.noticeSwitch()
            SpeedMineActions.hold(self, hand)
            true
        }
    }

    private fun keepTool(putBack: () -> Boolean) {
        letGo = putBack
        SpeedMineTasks.later(HOLD_TICKS) { if (letGo === putBack) letGoOfTool() }
    }

    // Goes back to the item from before Normal switched, once the block is gone.
    private fun goBack(level: ClientLevel, self: LocalPlayer): Boolean {
        val slot = SpeedMineState.returnSlot
        val target = SpeedMineState.target
        if (slot == -1 || (target != null && SpeedMineTools.canBreak(level, self, target.pos))) return false
        SpeedMineState.returnSlot = -1
        if (MineSwapGroup.mode.value != MineSwap.NORMAL || !MineSwapGroup.swapBack.value) return false
        SpeedMineActions.hold(self, slot)
        return true
    }

    // The server ignored us, so mine the block from the beginning.
    private fun startOver(level: ClientLevel, self: LocalPlayer) {
        val pos = SpeedMineState.target?.pos ?: return
        SpeedMineActions.reset(level, self)
        SpeedMineState.isCounting = false
        SpeedMineTasks.later(RETRY_TICKS) {
            SpeedMineState.isCounting = true
            // The player may have clicked another block by now, or the server may have broken this one after all.
            val isFree = SpeedMineState.target == null && SpeedMineState.selected == pos
            if (isFree && SpeedMineTools.canBreak(level, self, pos)) {
                SpeedMineClick.click(level, self, pos, forced = true)
            }
        }
    }

    private fun shouldLook(self: LocalPlayer, target: MinedBlock): Boolean {
        val limit = MineRotateGroup.limit.value
        if (limit >= 1.0) return true
        if (target.progress / SpeedMine.damage.value < limit) return false
        return MineSwapGroup.mode.value != MineSwap.NONE || !MineRebreakGroup.holdingBest.value ||
            SpeedMineState.toolSlot == self.inventory.selectedSlot
    }

    private fun lookAt(level: ClientLevel, self: LocalPlayer, pos: BlockPos) {
        if (!MineRotateGroup.enabled) return
        val corner = Vec3.atLowerCornerOf(pos)
        val sides = listOf(0.05, 0.95)
        val points = sides.flatMap { x -> sides.flatMap { y -> sides.map { z -> corner.add(x, y, z) } } }
        CrystalRotation.lookOnceAt(
            points.firstOrNull { CrystalBlocks.canSee(level, self, it) } ?: Vec3.atCenterOf(pos)
        )
        isLooking = true
    }

    // With a player next to it, obsidian should break right after a crystal was placed.
    private fun isWaitingForCrystal(level: ClientLevel, self: LocalPlayer, pos: BlockPos): Boolean {
        if (!level.getBlockState(pos).`is`(Blocks.OBSIDIAN)) return false
        val block = AABB(pos)
        val hasCrystal = level.getEntitiesOfClass(EndCrystal::class.java, block.inflate(3.0))
            .any { it.boundingBox.inflate(0.0, 0.25, 0.0).intersects(block) }
        if (hasCrystal) return false
        val hasPlayer = level.getEntitiesOfClass(Player::class.java, block.inflate(3.0))
            .any { it !== self && it.boundingBox.inflate(1.0, 0.0, 1.0).expandTowards(0.0, 1.0, 0.0).intersects(block) }
        return hasPlayer && !SpeedMineState.breakTimer.passed(CrystalConnection.scaled(CRYSTAL_WAIT))
    }

    private fun breakTarget(level: ClientLevel, self: LocalPlayer, target: MinedBlock) {
        val pos = target.pos
        val hand = self.inventory.selectedSlot
        val handItem = self.mainHandItem.item
        val slot = SpeedMineState.toolSlot
        val swap = MineSwapGroup.mode.value
        val rebreak = MineRebreakGroup.mode.value
        val isOwnShulker = SpeedMineProgress.isOwnShulker(level, pos)

        var putBack: (() -> Boolean)? = { true }
        if (swap == MineSwap.NONE || slot == -1 || slot == hand) {
            if (rebreak == MineRebreak.INSTANT && MineRebreakGroup.holdingBest.value && slot != hand) return
        } else {
            if (swap == MineSwap.NORMAL) SpeedMineState.returnSlot = hand
            putBack = SpeedMineActions.hold(self, slot)
        }
        // We can't move items while a chest is open. Breaking without the tool would fail, so try again next tick.
        if (putBack == null) return

        SpeedMineState.instantTimer.restart()
        SpeedMineState.breakTimer.restart()
        brokenPos = pos
        brokenTimer.restart()
        if (SpeedMine.swing.value) SpeedMineActions.sendSwing(self)
        // Don't send our position here. Servers kick players who send it twice in a tick.
        SpeedMineReply.start(pos)
        val face = SpeedMineActions.face(level, self, pos)
        SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, pos, face)
        if (rebreak == MineRebreak.FAST) {
            SpeedMineActions.send(level, Action.ABORT_DESTROY_BLOCK, pos, face)
            SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, pos, face)
            SpeedMineActions.send(level, Action.START_DESTROY_BLOCK, pos, face)
            SpeedMineState.target = null
        }

        if (swap == MineSwap.SILENT && slot != -1) {
            val undo = {
                val isDone = putBack()
                if (isDone) CrystalMining.waitForBlock = false
                isDone
            }
            if (MineSwapGroup.efficiency.value == MineEfficiency.TICK || !undo()) keepTool(undo)
            if (MineSwapGroup.alternative.value) checkHandLater(self, hand, handItem, slot)
        }
        if (rebreak != MineRebreak.INSTANT || isOwnShulker) SpeedMineActions.reset(level, self)
    }

    // The server may have undone only one of our two swaps.
    private fun checkHandLater(self: LocalPlayer, hand: Int, item: Item, slot: Int) {
        val id = ++swapId
        SpeedMineTasks.later(HOLD_TICKS) {
            if (id == swapId && self.inventory.getItem(hand).item !== item) {
                CrystalSwap.exchange(self, slot, hand)
            }
        }
    }
}
