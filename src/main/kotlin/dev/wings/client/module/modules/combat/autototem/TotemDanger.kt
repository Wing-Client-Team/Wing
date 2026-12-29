package dev.wings.client.module.modules.combat

import dev.wings.client.shared.ExplosionDamage
import dev.wings.client.shared.MovementPrediction
import dev.wings.client.shared.Players
import dev.wings.client.shared.Timer
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB

// Watches for crystals that could kill us if they blew up now.
object TotemDanger {
    private const val RANGE_SQUARED = 144.0
    private const val REMEMBER = 750.0
    private const val TICKS_AHEAD = 5

    private val timer = Timer()

    // A totem in the main hand saves us already.
    private fun isWatching(self: LocalPlayer): Boolean {
        if (self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING)) return false
        return AutoTotem.lethal.value || AutoTotem.health.value <= AutoTotem.health.minimum
    }

    fun isInDanger(self: LocalPlayer): Boolean {
        return isWatching(self) && !timer.passed(REMEMBER)
    }

    // Keeps looking even while unused, so switching Lethal on or putting a totem away counts at once.
    fun scan(self: LocalPlayer) {
        val crystals = self.level().getEntitiesOfClass(EndCrystal::class.java, self.boundingBox.inflate(13.0)) {
            self.distanceToSqr(it) <= RANGE_SQUARED
        }
        if (crystals.isEmpty()) return
        val boxes = boxes(self)
        if (crystals.any { isLethal(self, it, boxes) }) timer.restart()
    }

    // Returns true if this new crystal could kill us.
    fun onCrystal(self: LocalPlayer, crystal: EndCrystal): Boolean {
        if (!isWatching(self) || self.distanceToSqr(crystal) > RANGE_SQUARED) return false
        if (!isLethal(self, crystal, boxes(self))) return false
        timer.restart()
        return true
    }

    // Where we will be in the next few ticks.
    private fun boxes(self: LocalPlayer) = MovementPrediction.predict(self).drop(1).take(TICKS_AHEAD).distinct()

    private fun isLethal(self: LocalPlayer, crystal: EndCrystal, boxes: List<AABB>): Boolean {
        val health = Players.health(self)
        return boxes.any {
            val damage = ExplosionDamage.at(crystal.position(), self, it, ExplosionDamage.CRYSTAL_POWER)
            damage > 0f && damage >= health
        }
    }
}
