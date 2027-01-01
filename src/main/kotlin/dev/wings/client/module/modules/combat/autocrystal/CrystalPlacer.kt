package dev.wings.client.module.modules.combat

import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.MovementPrediction
import dev.wings.client.shared.PlacedBlocks
import dev.wings.client.shared.ServerState
import dev.wings.mixin.player.MultiPlayerGameModeAccessor
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.tags.BlockTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

object CrystalPlacer {
    private const val WEAK_DAMAGE = 5f
    private const val WEAK_DELAY = 500.0
    private val SIDES = listOf(0.05, 0.95)
    private val HEIGHTS = listOf(0.05, 0.95, 0.99)

    fun tick(level: ClientLevel, self: LocalPlayer) {
        if (CrystalState.placeTimer.passed(CrystalPlace.delay.value)) place(level, self)
    }

    // Also called right after an instant hit, which doesn't wait for the delay.
    fun place(level: ClientLevel, self: LocalPlayer) {
        if (!CrystalPlace.enabled || CrystalSwap.isPenalized || CrystalMining.isWaitingForBlock()) return

        val spot = CrystalState.spot
        if (spot == null || !CrystalRules.isTarget(self, spot.target)) return CrystalSwap.goBack(self)
        if (isWeak(spot) && !CrystalState.placeTimer.passed(ServerState.scaled(WEAK_DELAY))) return
        // The search ran a moment ago, and the target may have moved since.
        if (damage(spot.target, spot.base) < CrystalRules.minDamage(self, spot.target, CrystalUse.PLACE)) {
            return CrystalSwap.goBack(self)
        }

        if (!CrystalBlocks.isBase(level, spot.base)) {
            if (spot.kind == CrystalSpotKind.NEEDS_OBSIDIAN && CrystalPlace.basePlace.value) {
                CrystalObsidian.place(level, self, spot.base)
            }
            return
        }
        if (CrystalPlace.limit.value && !CrystalBlocks.isEmpty(level, self, spot.base, BlockPlacing.entitiesNear(level, self))) return
        if (level.getBlockState(spot.base.above()).`is`(BlockTags.FIRE)) return putOutFire(self, spot.base.above())

        // Without Sequential, only place where a crystal was just hit.
        val hitBase = CrystalState.hitBase
        if (CrystalPlace.sequential.value == CrystalSequential.NONE && hitBase != null && hitBase != spot.base) return

        // The crystal would be there first, and is wider than a block.
        if (PlacedBlocks.isComing(AABB(spot.base.above()).inflate(0.5, 0.0, 0.5).expandTowards(0.0, 1.0, 0.0))) return

        if (self.offhandItem.`is`(Items.END_CRYSTAL)) {
            place(level, self, spot.base, InteractionHand.OFF_HAND)
        } else if (!CrystalSwap.rest()) {
            if (!CrystalBreaker.freeHand(self)) return
            CrystalSwap.with(self, Items.END_CRYSTAL) { place(level, self, spot.base, InteractionHand.MAIN_HAND) }
        }
    }

    private fun isWeak(spot: CrystalSpot): Boolean {
        val slow = CrystalFacePlace.damageSync.value || CrystalState.obsidianOnTarget
        return slow && spot.damage < CrystalPlace.minDamage.value && spot.damage < WEAK_DAMAGE
    }

    private fun damage(target: Player, base: BlockPos): Float {
        val crystal = CrystalBlocks.crystalOn(base)
        val mined = CrystalMining.almostMined()
        val predicted = CrystalDamage.at(crystal, target, CrystalPrediction.box(target), base, mined)
        // If the guess is only a little too low, see whether it works on the player's current position.
        if (!CrystalExtrapolation.enabled || CrystalExtrapolation.ticks.value < 1.0 || predicted <= 2f) return predicted
        return maxOf(predicted, CrystalDamage.at(crystal, target, MovementPrediction.serverBox(target), base, mined))
    }

    private fun putOutFire(self: LocalPlayer, pos: BlockPos) {
        for (action in listOf(
            ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
            ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK
        )) {
            self.connection.send(ServerboundPlayerActionPacket(action, pos, Direction.DOWN))
        }
    }

    private fun place(level: ClientLevel, self: LocalPlayer, base: BlockPos, hand: InteractionHand) {
        val gameMode = Minecraft.getInstance().gameMode as? MultiPlayerGameModeAccessor ?: return
        val faces = BlockPlacing.facesTowards(level, self, base)
        val seen = findVisiblePoint(level, self, base, faces)
        val face = seen?.direction ?: faces.firstOrNull() ?: Direction.DOWN
        val center = Vec3.atCenterOf(base).add(face.unitVec3.scale(0.5))
        val rotate = CrystalRotate.enabled && CrystalRotate.place.value
        // If we hit a crystal this tick, keep looking at that one.
        if (rotate && !CrystalBreaker.hasRotated) CrystalRotation.lookAt(seen?.location ?: center)

        // Sent directly, since the client doesn't know yet that the last crystal is gone.
        val swing = self.getItemInHand(hand).interactAnimation
        gameMode.`wing$ensureHasSentCarriedItem`()
        gameMode.`wing$startPrediction`(level) { sequence ->
            ServerboundUseItemOnPacket(hand, BlockHitResult(center, face, base, false), sequence)
        }
        self.swing(hand, swing, false)

        CrystalState.lastBase = base
        CrystalState.placeTimer.restart()
        CrystalRenderer.add(base)
    }

    // The closest point of the block that isn't covered.
    private fun findVisiblePoint(
        level: ClientLevel, self: LocalPlayer, base: BlockPos, faces: List<Direction>
    ): BlockHitResult? {
        val eye = self.eyePosition
        return SIDES.flatMap { x -> SIDES.flatMap { z -> HEIGHTS.map { y -> Vec3.atLowerCornerOf(base).add(x, y, z) } } }
            .filter { eye.distanceTo(it) <= CrystalPlace.range.value }
            .map { level.clip(ClipContext(eye, it, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, self)) }
            .filter { it.type == HitResult.Type.BLOCK && it.blockPos == base }
            .filter { !CrystalPlace.strictDirection.value || it.direction in faces }
            .minByOrNull { eye.distanceToSqr(it.location) }
    }
}
