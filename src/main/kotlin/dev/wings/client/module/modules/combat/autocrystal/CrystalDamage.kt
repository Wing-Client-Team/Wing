package dev.wings.client.module.modules.combat

import dev.wings.client.shared.ExplosionDamage
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

// What the server will deal when a crystal explodes, with the armor settings of Auto Crystal.
object CrystalDamage {
    private val bestArmor: Boolean
        get() = AutoCrystal.enabled && CrystalTargeting.assumeBestArmor.value

    fun at(crystal: Vec3, player: Player, box: AABB, base: BlockPos? = null, mined: BlockPos? = null): Float {
        return ExplosionDamage.at(crystal, player, box, ExplosionDamage.CRYSTAL_POWER, bestArmor, base, mined)
    }

    fun possible(crystal: Vec3, player: Player, box: AABB): Float {
        return ExplosionDamage.possible(crystal, player, box, ExplosionDamage.CRYSTAL_POWER, bestArmor)
    }
}
