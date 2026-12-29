package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.Attacks
import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.ItemSwap
import dev.wings.client.shared.PacketQueue
import dev.wings.client.shared.PlaceClick
import dev.wings.client.shared.PlaceLimit
import dev.wings.client.shared.PlaceRules
import dev.wings.client.shared.PlacedBlocks
import dev.wings.client.shared.Rotations
import dev.wings.client.shared.ServerMovement
import dev.wings.client.shared.StrongBlocks
import dev.wings.client.shared.Timer
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.Vec3

// The base of all modules that keep placing blocks. They only have to say where.
// Call finishSettings at the end of init, so the settings of the module come before the last ones of this class.
abstract class PlaceModule(name: String, description: String) : Module(name, description, ModuleTags.COMBAT) {
    private companion object {
        const val REACH = 6.0
        const val NEAR_CRYSTAL = 2.0
        const val JUMP_HEIGHT = 0.4
        const val MAX_FAILURES = 30
        const val SCREEN_TIME = 100.0
    }

    // Everything that is sent after turning to one point.
    private class Batch(val lookAt: Vec3, val clicks: MutableList<PlaceClick>)

    private val delay = setting(
        NumberSetting("Delay", 50.0, 0.0, 250.0, 1.0, "ms", "Time to wait after placing blocks.")
    )
    private val blocksPerTick = setting(
        NumberSetting("Blocks Per Tick", 8.0, 1.0, 8.0, 1.0, "", "How many blocks to place at once.")
    )
    private val resend = setting(
        BooleanSetting("Resend", true, "Try again after Delay, even if the server didn't answer yet.")
    )
    private val airPlace = setting(BooleanSetting("Air Place", false, "Place without a block next to it."))
    protected val strictDirection = setting(
        BooleanSetting("Strict Direction", false, "Only click on sides that face you.")
    )
    private val raytrace = setting(BooleanSetting("Raytrace", false, "Only click on blocks you can see."))
    private val rotate = setting(
        BooleanSetting("Rotate", false, "Look at blocks and crystals. Only the server sees it.")
    )
    protected val attack = BooleanSetting("Attack", true, "Break crystals that are in the way.")
    val autoDisable = PlaceDisableGroup(name)
    private val limit = PlaceLimitGroup(name)
    private val predict = PlacePredictGroup(name)
    private val render = PlaceRenderGroup(name)

    private val placeTimer = Timer()
    private val crystals = PlaceCrystals()
    private var failures = 0
    private var skipsNext = false

    // The height we last stood on.
    var groundY = 0.0

    val hasJustPlaced: Boolean
        get() = !placeTimer.passed(SCREEN_TIME)

    protected fun finishSettings() {
        setting(attack)
        subModule(limit)
        subModule(predict)
        subModule(autoDisable)
        subModule(render)
        PlaceModules.add(this)
    }

    // Where blocks should be, the most important ones first. Places that are full already do no harm.
    // Include those where expectsBreak is true.
    protected abstract fun findPositions(level: ClientLevel, self: LocalPlayer, block: Block?): List<BlockPos>

    protected open fun findBlock(self: LocalPlayer): Int? = StrongBlocks.find(self)

    // Whether to place blocks as soon as any block changes.
    protected open val isSequential: Boolean
        get() = false

    override fun onEnable() {
        failures = 0
        skipsNext = false
        Minecraft.getInstance().player?.let { groundY = it.y }
    }

    override fun onDisable() {
        Minecraft.getInstance().player?.let { crystals.putSwordAway(it, now = true) }
    }

    // Whether a block that is still there should be placed again already.
    protected fun expectsBreak(self: LocalPlayer, pos: BlockPos): Boolean = predict.expectsBreak(self, pos)

    fun tick(level: ClientLevel, self: LocalPlayer) {
        crystals.putSwordAway(self)
        update(level, self, now = false, waits = true)
    }

    // Delay is for trying again, so it shouldn't keep us from replacing a block that just broke.
    fun onBlockUpdate(level: ClientLevel, self: LocalPlayer, hasBroken: Boolean) {
        if (isSequential) update(level, self, now = true, waits = !hasBroken)
    }

    // Places blocks right away if a crystal appears next to them. Doesn't wait for Delay.
    fun onCrystal(level: ClientLevel, self: LocalPlayer, crystal: EndCrystal) {
        // With a tool in the hand, the server would refuse the blocks, and the block we mine would be lost.
        if (!attack.value || PlaceModules.isHandBusy()) return
        val slot = findBlock(self)
        val positions = findOpenPositions(level, self, slot, now = true)
        val cell = crystal.blockPosition()
        if (positions.any { it.distSqr(cell) < NEAR_CRYSTAL * NEAR_CRYSTAL }) {
            if (CrystalBreak.instant.value == CrystalInstant.NONE) return
            if (!crystals.isLethal(self, crystal)) {
                if (!crystals.prepare(self)) return
                crystals.hitNow(self, crystal, slot, rotate.value)
            }
        }
        placeAll(level, self, positions, slot, now = true)
    }

    fun onChorus() {
        if (autoDisable.chorus.value) setEnabled(false) else skipsNext = true
    }

    // Now: we are between two ticks, so nothing has to wait for the movement packet.
    private fun update(level: ClientLevel, self: LocalPlayer, now: Boolean, waits: Boolean) {
        if (self.isPassenger) return
        val justMoved = PlaceModules.justMoved
        if (justMoved) groundY = self.y
        if (skipsNext) {
            skipsNext = false
            return
        }
        if (PlaceModules.isHandBusy() || self.isSpectator || !self.isAlive || self.isSleeping) return
        if (!justMoved && hasJumped(self)) {
            setEnabled(false)
            return
        }
        // Predict has to try every tick.
        val onlyExpected = waits && !placeTimer.passed(delay.value)
        if (onlyExpected && !predict.enabled) return
        val slot = findBlock(self)
        val open = findOpenPositions(level, self, slot, now)
        val positions = if (onlyExpected) open.filterNot { level.getBlockState(it).canBeReplaced() } else open
        if (positions.isEmpty()) return
        // Between ticks, there may have been a hit already.
        val canHit = attack.value && !(now && Attacks.hasAttacked)
        // We may hear about a crystal before the block it replaced. It wasn't in the way then, but it is now.
        val isNew = !waits && CrystalBreak.instant.value != CrystalInstant.NONE
        val crystal = if (canHit) crystals.find(level, self, positions, isNew) else null
        if (crystal != null) {
            if (!crystals.prepare(self)) return
            if (now) {
                crystals.hitNow(self, crystal, slot, rotate.value)
            } else {
                crystals.hit(self, crystal, slot, rotate.value)
            }
        }
        // The answer to one block is two updates. Trying the others again for each would double the packets every time.
        val wanted = positions.filter {
            if (now) isUrgent(level, it) else resend.value || !PlacedBlocks.isWaiting(it)
        }
        placeAll(level, self, wanted, slot, now)
    }

    private fun hasJumped(self: LocalPlayer): Boolean {
        val height = self.y - groundY
        if (self.onGround()) groundY = self.y
        return height >= JUMP_HEIGHT && !self.onGround() && autoDisable.jump.value
    }

    private fun findOpenPositions(level: ClientLevel, self: LocalPlayer, slot: Int?, now: Boolean): List<BlockPos> {
        val block = slot?.let { StrongBlocks.blockOf(self.inventory.getItem(it)) }
        val positions = findPositions(level, self, block).filter { isInReach(self, it) }
        if (slot != null) breakSoftBlocks(level, self, positions, now)
        return positions.filter {
            BlockPlacing.hasRoom(level, it, block, ignoreCrystals = attack.value, isFree = expectsBreak(self, it))
        }
    }

    private fun isInReach(self: LocalPlayer, pos: BlockPos): Boolean {
        return self.eyePosition.distanceToSqr(Vec3.atLowerCornerOf(pos)) <= REACH * REACH
    }

    // Torches and so on would block the place, but break at once.
    private fun breakSoftBlocks(level: ClientLevel, self: LocalPlayer, positions: List<BlockPos>, now: Boolean) {
        val soft = positions.filter { pos ->
            val state = level.getBlockState(pos)
            !state.canBeReplaced() && state.getDestroySpeed(level, pos) == 0f
        }
        if (soft.isEmpty()) return
        val action = { soft.forEach { BlockPlacing.breakSoft(self, it) } }
        if (now) return action()
        PacketQueue.hold(action)
        PacketQueue.release(self)
    }

    private fun placeAll(level: ClientLevel, self: LocalPlayer, positions: List<BlockPos>, slot: Int?, now: Boolean) {
        if (positions.isEmpty()) return
        if (slot == null) {
            if (++failures >= MAX_FAILURES) {
                self.sendSystemMessage(Component.literal("$name is out of blocks."))
                setEnabled(false)
            }
            return
        }
        failures = 0
        val clicks = chooseClicks(level, self, positions, self.inventory.getItem(slot).count, now)
        if (clicks.isEmpty()) return
        clicks.forEach { render.add(it.pos) }
        when {
            !rotate.value && now -> withSlot(self, slot) { clicks.forEach { BlockPlacing.click(level, self, it) } }
            // The server checks our reach and our hitbox, so it has to know where we are first.
            !rotate.value -> ServerMovement.afterSending {
                withSlot(self, slot) { clicks.forEach { BlockPlacing.click(level, self, it) } }
            }
            else -> placeTurned(level, self, clicks, slot, now)
        }
    }

    // Really missing, and we didn't try yet.
    private fun isUrgent(level: ClientLevel, pos: BlockPos): Boolean =
        level.getBlockState(pos).canBeReplaced() && !PlacedBlocks.isWaiting(pos)

    private fun chooseClicks(
        level: ClientLevel, self: LocalPlayer, positions: List<BlockPos>, items: Int, now: Boolean
    ): List<PlaceClick> {
        val most = minOf(blocksPerTick.value.toInt(), items)
        val rules = PlaceRules(strictDirection.value, raytrace.value, airPlace.value)
        val clicks = mutableListOf<PlaceClick>()
        val (urgent, others) = positions.partition { isUrgent(level, it) }
        for (pos in urgent + others) {
            val left = if (pos in urgent) limit.left else limit.shareLeft
            if (clicks.size >= minOf(most, left)) break
            // The server refuses blocks as long as the old one is there, so nothing may count on those.
            // Without a neighbor, we would click the old block and put another one on top.
            val isGone = level.getBlockState(pos).canBeReplaced()
            clicks += BlockPlacing.clickFor(level, self, pos, if (isGone) rules else rules.withoutAir()) ?: continue
            if (!isGone) continue
            PlacedBlocks.add(pos, isUnsent = !now)
            placeTimer.restart()
        }
        if (!now) PlaceLimit.plan(clicks.size)
        return clicks
    }

    private fun placeTurned(level: ClientLevel, self: LocalPlayer, clicks: List<PlaceClick>, slot: Int, now: Boolean) {
        val batches = split(level, self, clicks)
        if (now) return withSlot(self, slot) {
            for (batch in batches) {
                Rotations.sendNow(self, batch.lookAt)
                batch.clicks.forEach { BlockPlacing.click(level, self, it) }
            }
        }
        val original = self.inventory.selectedSlot
        for (batch in batches) PacketQueue.hold(batch.lookAt) {
            if (batch === batches.first()) ItemSwap.selectLikePlayer(self, slot)
            batch.clicks.forEach { BlockPlacing.click(level, self, it) }
            if (batch === batches.last()) ItemSwap.selectLikePlayer(self, original)
        }
    }

    // Looking at one block may be enough for some of the next ones.
    private fun split(level: ClientLevel, self: LocalPlayer, clicks: List<PlaceClick>): List<Batch> {
        val batches = mutableListOf<Batch>()
        for (click in clicks) {
            val last = batches.lastOrNull()
            val direction = last?.lookAt?.subtract(self.eyePosition)
            if (direction != null && BlockPlacing.isInView(level, self, click.pos, direction)) {
                last.clicks += click
            } else {
                batches += Batch(click.lookAt, mutableListOf(click))
            }
        }
        return batches
    }

    private fun withSlot(self: LocalPlayer, slot: Int, action: () -> Unit) {
        val original = self.inventory.selectedSlot
        ItemSwap.selectLikePlayer(self, slot)
        try {
            action()
        } finally {
            ItemSwap.selectLikePlayer(self, original)
        }
    }
}
