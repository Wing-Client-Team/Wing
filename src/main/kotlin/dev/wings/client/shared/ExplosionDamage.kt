package dev.wings.client.shared

import net.minecraft.core.BlockPos
import net.minecraft.world.Difficulty
import net.minecraft.world.damagesource.CombatRules
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes
import kotlin.math.floor

// Works out what the server will deal when something explodes.
object ExplosionDamage {
    const val CRYSTAL_POWER = 6.0
    private const val MAX_PROTECTION = 20

    // Weaker blocks are blown away by the first explosions, so they don't count as cover.
    private const val COVER_RESISTANCE = 600f

    // Damage from an explosion at the given point to a player who stands in the box.
    // The solid block counts as there even before it is placed, and the gone block as gone even before it breaks.
    // Best armor means the player is treated as if all of it had the most protection possible.
    fun at(
        center: Vec3, player: Player, box: AABB, power: Double, bestArmor: Boolean = false,
        solid: BlockPos? = null, gone: BlockPos? = null
    ): Float = damage(center, player, box, power, bestArmor) { exposure(player.level(), center, box, solid, gone) }

    // Damage with nothing in the way. Much faster, so use it to rule out spots.
    fun possible(center: Vec3, player: Player, box: AABB, power: Double, bestArmor: Boolean = false): Float {
        return damage(center, player, box, power, bestArmor) { 1.0 }
    }

    private inline fun damage(
        center: Vec3, player: Player, box: AABB, power: Double, bestArmor: Boolean, exposure: () -> Double
    ): Float {
        if (player.abilities.invulnerable) return 0f
        // Explosions reach twice their power.
        val reach = power * 2.0
        val distance = box.bottomCenter.distanceTo(center) / reach
        if (distance > 1.0) return 0f
        val impact = (1.0 - distance) * exposure()
        val raw = ((impact * impact + impact) / 2.0 * 7.0 * reach + 1.0).toFloat()
        return afterArmor(player, scale(player.level().difficulty, raw), bestArmor)
    }

    // The part of the hitbox the explosion can see. Same grid of points as in ServerExplosion.
    private fun exposure(level: Level, center: Vec3, box: AABB, solid: BlockPos?, gone: BlockPos?): Double {
        val stepX = 1.0 / (box.xsize * 2.0 + 1.0)
        val stepY = 1.0 / (box.ysize * 2.0 + 1.0)
        val stepZ = 1.0 / (box.zsize * 2.0 + 1.0)
        val offsetX = (1.0 - floor(1.0 / stepX) * stepX) / 2.0
        val offsetZ = (1.0 - floor(1.0 / stepZ) * stepZ) / 2.0
        var seen = 0
        var total = 0
        var x = 0.0
        while (x <= 1.0) {
            var y = 0.0
            while (y <= 1.0) {
                var z = 0.0
                while (z <= 1.0) {
                    val point = Vec3(
                        box.minX + box.xsize * x + offsetX, box.minY + box.ysize * y, box.minZ + box.zsize * z + offsetZ
                    )
                    if (!isCovered(level, point, center, solid, gone)) seen++
                    total++
                    z += stepZ
                }
                y += stepY
            }
            x += stepX
        }
        return seen.toDouble() / total
    }

    private fun isCovered(level: Level, from: Vec3, to: Vec3, solid: BlockPos?, gone: BlockPos?): Boolean {
        return BlockGetter.traverseBlocks(from, to, Unit, { _, pos ->
            val state = level.getBlockState(pos)
            val shape = when {
                pos == gone -> null
                pos == solid -> Shapes.block()
                state.block.explosionResistance < COVER_RESISTANCE -> null
                else -> state.getCollisionShape(level, pos)
            }
            if (shape?.clip(from, to, pos) != null) true else null
        }, { false })
    }

    private fun scale(difficulty: Difficulty, damage: Float): Float = when (difficulty) {
        Difficulty.PEACEFUL -> 0f
        Difficulty.EASY -> minOf(damage / 2f + 1f, damage)
        Difficulty.NORMAL -> damage
        Difficulty.HARD -> damage * 1.5f
    }

    private fun afterArmor(player: Player, damage: Float, bestArmor: Boolean): Float {
        if (damage <= 0f) return 0f
        val protection = if (bestArmor) MAX_PROTECTION else protection(player)
        val source = player.damageSources().explosion(null, null)
        val toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS).toFloat()
        val afterArmor = CombatRules.getDamageAfterAbsorb(player, damage, source, player.armorValue.toFloat(), toughness)
        val resistance = player.getEffect(MobEffects.RESISTANCE)?.let { it.amplifier + 1 } ?: 0
        val afterEffects = afterArmor * (1f - 0.2f * resistance).coerceAtLeast(0f)
        return CombatRules.getDamageAfterMagicAbsorb(afterEffects, protection.toFloat())
    }

    // The game only adds up enchantments on the server, so read them from the armor.
    private fun protection(player: Player): Int {
        return EquipmentSlot.entries.filter { it.isArmor }.sumOf { slot ->
            player.getItemBySlot(slot).enchantments.entrySet().sumOf { entry ->
                when {
                    entry.key.`is`(Enchantments.PROTECTION) -> entry.intValue
                    entry.key.`is`(Enchantments.BLAST_PROTECTION) -> 2 * entry.intValue
                    else -> 0
                }
            }
        }
    }
}
