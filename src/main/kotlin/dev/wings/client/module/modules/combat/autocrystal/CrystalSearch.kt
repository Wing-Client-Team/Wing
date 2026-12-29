package dev.wings.client.module.modules.combat

import dev.wings.client.shared.BlockPlacing
import dev.wings.client.shared.Friends
import dev.wings.client.shared.Players
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.tags.ItemTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

// Best kind first.
enum class CrystalSpotKind { VISIBLE, BEHIND_WALL, NEEDS_OBSIDIAN }

class CrystalSpot(val base: BlockPos, val target: Player, val damage: Float, val kind: CrystalSpotKind) {
    fun isBetterThan(other: CrystalSpot?): Boolean {
        return other == null || kind < other.kind || (kind == other.kind && damage >= other.damage)
    }
}

// What the search looks at.
private class World(
    val level: ClientLevel, val self: LocalPlayer, val players: List<Player>, val entities: List<Entity>, val mined: BlockPos?
)

// Finds the best block to place a crystal on.
object CrystalSearch {
    private const val LEAST_DAMAGE = 0.5f
    private const val SHULKER_PAUSE = 50.0

    private val executor = Executors.newVirtualThreadPerTaskExecutor()
    private var search: CompletableFuture<CrystalSpot?>? = null

    fun cancel() {
        search?.complete(null)
        search = null
    }

    // Checking every block is slow, so it runs in the background. Called every frame.
    fun update(level: ClientLevel, self: LocalPlayer) {
        if (isHoldingShulker(self)) return
        search?.let { running ->
            if (!running.isDone) return
            val spot = running.join()
            CrystalState.spot = spot
            // Attack whoever takes the most damage.
            if (spot != null) CrystalState.target = spot.target
        }
        if (!CrystalRules.isTarget(self, CrystalState.target)) CrystalState.target = null

        val players = level.players().toList()
        val entities = BlockPlacing.entitiesNear(level, self)
        // The world can change while we look at it. If that breaks a search, the next one starts right away.
        search = CompletableFuture.supplyAsync({ find(level, self, players, entities) }, executor).exceptionally { null }
    }

    // Leave the player alone while they handle shulker boxes.
    private fun isHoldingShulker(self: LocalPlayer): Boolean {
        val holding = self.mainHandItem.`is`(ItemTags.SHULKER_BOXES) || self.offhandItem.`is`(ItemTags.SHULKER_BOXES)
        if (holding) {
            CrystalState.shulkerTimer.restart()
            CrystalState.spot = null
            cancel()
        }
        return holding || !CrystalState.shulkerTimer.passed(SHULKER_PAUSE)
    }

    private fun find(level: ClientLevel, self: LocalPlayer, players: List<Player>, entities: List<Entity>): CrystalSpot? {
        val world = World(level, self, players, entities, CrystalMining.almostMined())
        val withObsidian = CrystalPlace.basePlace.value && CrystalObsidian.isNeeded(level, self, entities)
        val previous = CrystalState.spot?.base
            ?.takeIf { (withObsidian || CrystalBlocks.isBase(level, it)) && CrystalBlocks.hasRoom(level, self, it, entities) }
            ?.let { base -> bestTarget(world, base)?.let { (_, damage) -> base to damage.roundToInt() } }

        val range = CrystalPlace.range.value
        val offsets = -floor(range).toInt() until ceil(range).toInt()
        var best: CrystalSpot? = null
        for (x in offsets) for (y in offsets) for (z in offsets) {
            val base = BlockPos.containing(self.x + x, self.eyeY + y, self.z + z)
            val spot = check(world, base, best, withObsidian) ?: continue
            // Don't jump between spots that are about as good as each other.
            if (previous != null && base != previous.first && spot.damage <= previous.second) continue
            if (spot.isBetterThan(best)) best = spot
        }
        return best
    }

    private fun check(world: World, base: BlockPos, best: CrystalSpot?, withObsidian: Boolean): CrystalSpot? {
        val level = world.level
        val self = world.self
        val ready = CrystalBlocks.isBase(level, base)
        // Placing obsidian is the last resort.
        if (!ready && (!withObsidian || (best != null && best.kind != CrystalSpotKind.NEEDS_OBSIDIAN))) return null
        if (self.eyePosition.distanceTo(Vec3.atCenterOf(base)) > CrystalPlace.range.value) return null
        if (!CrystalBlocks.hasRoom(level, self, base, world.entities) || !CrystalBlocks.isInReach(level, self, base)) return null

        val (target, damage) = bestTarget(world, base) ?: return null
        val selfDamage = CrystalDamage.at(CrystalBlocks.crystalOn(base), self, CrystalPrediction.box(self), base)
        if (CrystalRules.isDangerous(self, target, selfDamage, damage, CrystalUse.PLACE)) return null

        val kind = when {
            !ready -> {
                val body = CrystalPrediction.box(target).minmax(target.boundingBox)
                if (body.intersects(base) || !CrystalObsidian.canPlace(level, base, world.entities)) return null
                CrystalSpotKind.NEEDS_OBSIDIAN
            }
            self.eyePosition.distanceTo(Vec3.atCenterOf(base)) <= CrystalPlace.wallRange.value ||
                CrystalBlocks.canSeeBlock(level, self, base) -> CrystalSpotKind.VISIBLE
            else -> CrystalSpotKind.BEHIND_WALL
        }
        return CrystalSpot(base, target, damage, kind)
    }

    // The player a crystal here would hurt the most, and by how much.
    private fun bestTarget(world: World, base: BlockPos): Pair<Player, Float>? {
        val self = world.self
        val crystal = CrystalBlocks.crystalOn(base)
        if (CrystalTargeting.antiFriendKill.value && killsFriend(world, crystal, base)) return null

        var best: Pair<Player, Float>? = null
        for (player in world.players) {
            if (!CrystalRules.isTarget(self, player)) continue
            if (!CrystalBlocks.isBase(world.level, base) && base.y > player.y + 1.5) continue
            if (CrystalTargeting.ignoreNakeds.value && Players.isNaked(player)) continue

            val box = CrystalPrediction.box(player)
            val needed = maxOf(CrystalRules.minDamage(self, player, CrystalUse.PLACE), LEAST_DAMAGE)
            // Looking for cover is slow, so first check whether the spot is any good without it.
            val possible = CrystalDamage.possible(crystal, player, box)
            if (possible <= (best?.second ?: 0f) || (possible < needed && possible < Players.health(player))) continue

            val damage = CrystalDamage.at(crystal, player, box, base, world.mined)
            val lethal = CrystalRules.outcome(player, damage).isLethal
            val near = box.bottomCenter.distanceTo(Vec3.atBottomCenterOf(base)) <= CrystalTargeting.crystalRange.value
            if (!near && !lethal && !CrystalState.obsidianOnTarget) continue
            if ((damage >= needed || lethal) && damage > (best?.second ?: 0f)) best = player to damage
        }
        return best
    }

    private fun killsFriend(world: World, crystal: Vec3, base: BlockPos): Boolean {
        return world.players.any { player ->
            (Friends.isFriend(player) || Players.isTeammate(world.self, player)) && player.isAlive &&
                CrystalDamage.at(crystal, player, CrystalPrediction.box(player), base, world.mined) >= Players.health(player)
        }
    }
}
