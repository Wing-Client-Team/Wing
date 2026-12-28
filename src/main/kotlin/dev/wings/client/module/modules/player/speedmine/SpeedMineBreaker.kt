package dev.wings.client.module.modules.player

import dev.wings.client.module.modules.combat.CriticalsJump
import dev.wings.client.module.modules.combat.CriticalsMovement
import dev.wings.client.module.modules.combat.CrystalMining
import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.ItemSwap
import dev.wings.client.shared.PacketQueue
import dev.wings.client.shared.Players
import dev.wings.client.shared.RotationPriority
import dev.wings.client.shared.Rotations
import dev.wings.client.shared.ServerMovement
import dev.wings.client.shared.ServerState
import dev.wings.client.shared.Timer
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.InteractionHand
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

    // Adding up small numbers doesn't end up exactly at 0.7.
    private const val ROUNDING = 0.0001f

    // Predict gives up once the block hasn't changed for this long.
    private const val PREDICT_TIME = 5000.0

    // While Predict holds the tool, wait this much longer than our ping for the block to change.
    private const val PREDICT_HOLD = 150.0

    // What the server wants to be mined.
    private const val MIN_DAMAGE = 0.7f

    // The tool we took out a tick early, and what was in our hand before.
    private class EarlyTool(val target: MinedBlock, val hand: Int, val item: Item, val slot: Int) {
        val pos = target.pos
        val heldSlot = if (MineSwapGroup.usesInventory) hand else slot
        var isUsed = false
        var wasUsed = false

        fun isInHand(self: LocalPlayer): Boolean = self.inventory.selectedSlot == heldSlot
    }

    // While this is set, we hold the tool until the server has noticed it.
    private var letGo: (() -> Boolean)? = null

    private var early: EarlyTool? = null

    private var isLooking = false
    private var waitsForMove = false
    private var brokenPos: BlockPos? = null
    private val brokenTimer = Timer()
    private var hasNews = false
    private val changeTimer = Timer()
    private var swapId = 0

    val isHoldingTool: Boolean
        get() = letGo != null

    // Whether the last block still needs something. While looking, it only breaks after the player moved.
    val isFinishing: Boolean
        get() = early != null || isLooking || waitsForMove

    fun hasJustBroken(pos: BlockPos): Boolean {
        return pos == brokenPos && !brokenTimer.passed(JUST_BROKEN)
    }

    // Whether the server may have removed this block, but hasn't told us about it yet.
    fun mayBeGone(self: LocalPlayer, pos: BlockPos): Boolean {
        return pos == brokenPos && !hasNews && !brokenTimer.passed(ServerState.ping(self) + JUST_BROKEN)
    }

    fun clear() {
        letGo = null
        early = null
        brokenPos = null
    }

    // Called by the mixin.
    fun onBlockUpdate(pos: BlockPos) {
        if (pos != brokenPos) return
        changeTimer.restart()
        hasNews = true
    }

    fun letGoOfTool() {
        early?.let {
            // Swapping items counted the hand as the fastest slot, but the tool goes back to its own.
            if (it.pos == SpeedMineState.target?.pos) SpeedMineState.toolSlot = it.slot
        }
        early = null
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
        val tool = early
        if (tool == null) {
            if (!isHoldingTool && !finishSecond(level, self)) advance(level, self)
            return
        }
        tool.isUsed = false
        val keepsPredicting = keepsPredicting(level, self, tool)
        val canUse = tool.isInHand(self) && tool.pos == SpeedMineState.target?.pos
        if (canUse && (!tool.wasUsed || keepsPredicting)) advance(level, self)
        if (waitsForMove) return
        // Either something came in between, or the server has had a tick to break the block with it.
        if (early === tool && !tool.isUsed && !keepsPredicting) {
            if (tool.wasUsed && tool.isInHand(self)) breakAgain(level, self, tool)
            letGoOfTool()
        }
    }

    // Our first try may have arrived a tick too early, if the connection isn't steady.
    private fun breakAgain(level: ClientLevel, self: LocalPlayer, tool: EarlyTool) {
        val target = SpeedMineState.target
        if (!countsStart || tool.target.wasBroken || (target != null && target !== tool.target)) return
        if (!SpeedMineTools.canBreak(level, self, tool.pos)) return
        val face = SpeedMineActions.face(level, self, tool.pos)
        SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, tool.pos, face)
    }

    // The server also counts the tick we started in. Only use that if we can try again: Fast starts over right away,
    // and Rotate would have to look at the block once more.
    private val countsStart: Boolean
        get() = !MineRotateGroup.enabled && MineRebreakGroup.mode.value != MineRebreak.FAST

    // The server doesn't need Efficiency anymore after a few seconds. Until then, breaking blocks we can't see yet only
    // works while we hold the tool.
    private fun keepsPredicting(level: ClientLevel, self: LocalPlayer, tool: EarlyTool): Boolean {
        val target = SpeedMineState.target ?: return false
        if (!tool.wasUsed || !tool.isInHand(self) || tool.pos != target.pos || !canPredict(target)) return false
        if (SpeedMineTools.isMinedWithoutEfficiency(level, self, target, tool.heldSlot)) return false
        return !changeTimer.passed(ServerState.ping(self) + PREDICT_HOLD)
    }

    private fun advance(level: ClientLevel, self: LocalPlayer) {
        if (goBack(level, self)) return
        if (SpeedMineReply.isOverdue(level, self)) {
            startOver(level, self)
            return
        }
        val target = SpeedMineState.target ?: return
        if (self.isSpectator || self.isCreative) return
        if (!SpeedMineTools.canBreak(level, self, target.pos)) {
            if (level.getBlockState(target.pos).isAir) predict(level, self, target)
            return
        }

        if (shouldLook(self, target)) lookAt(level, self, target.pos)
        val needsEarlyTool = needsEarlyTool(level, self, target)
        var progress = target.progress
        if (needsEarlyTool) progress += SpeedMineState.perTick
        if ((needsEarlyTool || early != null) && countsStart) progress += SpeedMineState.perTick + ROUNDING
        if (progress < SpeedMine.damage.value.toFloat()) return
        val delay = MineRebreakGroup.instantDelay.value * 1000.0
        if (MineRebreakGroup.isInstant && !SpeedMineState.instantTimer.passed(delay)) return
        if (MineRebreakGroup.assistant.value && isWaitingForCrystal(level, self, target.pos)) return
        if (needsEarlyTool) return takeEarly(self, target)
        if (seemsInAir(self)) return breakAfterMove(level, self, target)
        if (isRefusedInAir(level, self, target)) return
        onceLooking { breakTarget(level, self, target) }
    }

    // Criticals makes the server think that we jump.
    private fun seemsInAir(self: LocalPlayer): Boolean {
        return self.onGround() && (!ServerMovement.lastOnGround || CriticalsJump.isInAir)
    }

    // Tells the server that we stand on the ground, unless Criticals needs the next packet.
    private fun touchGround(self: LocalPlayer): Boolean {
        if (CriticalsMovement.isBusy) return false
        ServerMovement.change(self.y, onGround = true)
        return true
    }

    // The server only believes that we stand on the ground right after we say so.
    private fun breakAfterMove(level: ClientLevel, self: LocalPlayer, target: MinedBlock) {
        val tool = early
        waitsForMove = true
        touchGround(self)
        ServerMovement.afterSending {
            val isSame = SpeedMine.enabled && SpeedMineState.target === target && early === tool
            // Criticals may have used the packet. Then we try again in the next tick.
            if (isSame && ServerMovement.lastOnGround) breakTarget(level, self, target)
        }
    }

    // When we break a block, the server only looks at where we are right now. In the air, everything we mined counts less.
    private fun isRefusedInAir(level: ClientLevel, self: LocalPlayer, target: MinedBlock): Boolean {
        if (ServerMovement.lastOnGround) return false
        val slot = early?.heldSlot ?: SpeedMineState.toolSlot
        if (slot == -1) return false
        val perTick = SpeedMineTools.progressPerTick(level, self, target.pos, slot, onGround = false, willHold = true)
        return perTick * target.age < MIN_DAMAGE
    }

    // The server only notices Efficiency in the tick after we take the tool out.
    private fun needsEarlyTool(level: ClientLevel, self: LocalPlayer, target: MinedBlock): Boolean {
        val slot = SpeedMineState.toolSlot
        if (early != null || !MineSwapGroup.isEarly || slot == -1 || slot == self.inventory.selectedSlot) return false
        return !SpeedMineTools.isMinedWithoutEfficiency(level, self, target, slot)
    }

    private fun takeEarly(self: LocalPlayer, target: MinedBlock) {
        val hand = self.inventory.selectedSlot
        val item = self.mainHandItem.item
        val slot = SpeedMineState.toolSlot
        val putBack = SpeedMineActions.hold(self, slot) ?: return
        val tool = EarlyTool(target, hand, item, slot)
        val usesInventory = MineSwapGroup.usesInventory
        early = tool
        // Don't let an older check undo this swap.
        swapId++
        letGo = {
            // If the player switched meanwhile, stay on that slot.
            val isDone = (!usesInventory && !tool.isInHand(self)) || putBack()
            if (isDone && tool.wasUsed) CrystalMining.waitForBlock = false
            isDone
        }
    }

    // The server remembers what we mined, so it breaks the next block here as soon as we say so, even in the tick it
    // was placed. Waiting until we see the block would take as long as our ping.
    private fun predict(level: ClientLevel, self: LocalPlayer, target: MinedBlock) {
        if (!canPredict(target)) return
        val hand = self.inventory.selectedSlot
        val slot = if (early != null) hand else SpeedMineState.toolSlot
        if (slot == -1) return
        if (slot != hand) {
            if (!MineSwapGroup.isSilent) return
            if (!SpeedMineTools.isMinedWithoutEfficiency(level, self, target, slot)) return
            // Switching would stop us from eating.
            if (self.isUsingItem && self.usedItemHand == InteractionHand.MAIN_HAND) return
        }
        val putBack = SpeedMineActions.hold(self, slot) ?: return
        SpeedMineActions.send(
            level, Action.STOP_DESTROY_BLOCK, target.pos, SpeedMineActions.face(level, self, target.pos)
        )
        if (!putBack()) keepTool(putBack)
    }

    private fun canPredict(target: MinedBlock): Boolean {
        val rebreak = MineRebreakGroup
        if (!rebreak.isInstant || !rebreak.predict.value || rebreak.assistant.value) return false
        if (MineRotateGroup.enabled) return false
        return target.pos == brokenPos && rebreak.instantDelay.value <= 0.0 && !changeTimer.passed(PREDICT_TIME)
    }

    // The server has to know that we look at a block before we break it.
    private fun onceLooking(action: () -> Unit) {
        if (isLooking) PacketQueue.hold(action) else action()
    }

    fun startTick() {
        isLooking = false
        waitsForMove = false
    }

    // The server breaks this block itself. We only have to hold the right tool at that moment.
    private fun finishSecond(level: ClientLevel, self: LocalPlayer): Boolean {
        val second = SpeedMineState.second ?: return false
        if (second.pos == SpeedMineState.target?.pos || second.progress < 1f) return false
        if (Players.health(self) <= TOTEM_HEALTH && self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING)) return false
        if (seemsInAir(self) && !touchGround(self)) return false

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
        ItemSwap.noticeSwitch()
        self.connection.send(ServerboundSetCarriedItemPacket(slot))
        return {
            self.connection.send(ServerboundSetCarriedItemPacket(hand))
            ItemSwap.noticeSwitch()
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
        Rotations.lookAt(
            points.firstOrNull { BlockPlacing.canSee(level, self, it) } ?: Vec3.atCenterOf(pos),
            RotationPriority.HIGH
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
        return hasPlayer && !SpeedMineState.breakTimer.passed(ServerState.scaled(CRYSTAL_WAIT))
    }

    private fun breakTarget(level: ClientLevel, self: LocalPlayer, target: MinedBlock) {
        val pos = target.pos
        val tool = early
        val hand = tool?.hand ?: self.inventory.selectedSlot
        val handItem = tool?.item ?: self.mainHandItem.item
        val slot = tool?.heldSlot ?: SpeedMineState.toolSlot
        val swap = MineSwapGroup.mode.value
        val rebreak = MineRebreakGroup.mode.value
        val isOwnShulker = SpeedMineProgress.isOwnShulker(level, pos)

        var putBack: (() -> Boolean)? = { true }
        if (tool != null) {
            // Already in our hand. Stays there for another tick.
            tool.isUsed = true
            tool.wasUsed = true
        } else if (swap == MineSwap.NONE || slot == -1 || slot == hand) {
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
        hasNews = false
        changeTimer.restart()
        if (SpeedMine.swing.value) SpeedMineActions.sendSwing(self)
        // Don't send our position here. Servers kick players who send it twice in a tick.
        SpeedMineReply.start(self, pos)
        val face = SpeedMineActions.face(level, self, pos)
        SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, pos, face)
        if (rebreak == MineRebreak.FAST) {
            SpeedMineActions.send(level, Action.ABORT_DESTROY_BLOCK, pos, face)
            SpeedMineActions.send(level, Action.STOP_DESTROY_BLOCK, pos, face)
            SpeedMineActions.send(level, Action.START_DESTROY_BLOCK, pos, face)
            SpeedMineState.target = null
        }

        if (tool == null && swap == MineSwap.SILENT && slot != -1) {
            val undo = {
                val isDone = putBack()
                if (isDone) CrystalMining.waitForBlock = false
                isDone
            }
            if (MineSwapGroup.efficiency.value == MineEfficiency.TICK || !undo()) keepTool(undo)
        }
        if (MineSwapGroup.usesInventory && slot != -1) checkHandLater(self, hand, handItem, tool?.slot ?: slot)
        if (rebreak != MineRebreak.INSTANT || isOwnShulker) SpeedMineActions.reset(level, self)
    }

    // The server may have undone only one of our two swaps.
    private fun checkHandLater(self: LocalPlayer, hand: Int, item: Item, slot: Int) {
        val id = ++swapId
        SpeedMineTasks.later(HOLD_TICKS) {
            if (id != swapId) return@later
            if (isHoldingTool) {
                checkHandLater(self, hand, item, slot)
            } else if (self.inventory.getItem(hand).item !== item && !ItemSwap.exchange(self, slot, hand)) {
                // A chest is open. Try again once it's closed, unless the player moved the items.
                if (self.inventory.getItem(slot).item === item) checkHandLater(self, hand, item, slot)
            }
        }
    }
}
