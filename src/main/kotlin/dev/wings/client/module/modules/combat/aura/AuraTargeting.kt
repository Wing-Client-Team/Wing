package dev.wings.client.module.modules.combat

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.AgeableMob
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.NeutralMob
import net.minecraft.world.entity.animal.dolphin.Dolphin
import net.minecraft.world.entity.animal.fish.AbstractFish
import net.minecraft.world.entity.animal.squid.Squid
import net.minecraft.world.entity.animal.wolf.Wolf
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.monster.piglin.AbstractPiglin
import net.minecraft.world.entity.monster.piglin.Piglin
import net.minecraft.world.entity.monster.piglin.PiglinArmPose
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

// Chooses who to attack.
object AuraTargeting {
    private const val EXTRA_RANGE = 0.5
    private const val ANGER_TIME = 1000.0
    private const val NOT_LIVING_HEALTH = 2f
    private val ARMOR = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
    private val ATTACKING_POSES = setOf(
        PiglinArmPose.CROSSBOW_CHARGE, PiglinArmPose.CROSSBOW_HOLD, PiglinArmPose.ATTACKING_WITH_MELEE_WEAPON
    )

    // When each zombified piglin was last seen attacking.
    private val angerTimers = WeakHashMap<Entity, CrystalTimer>()

    fun find(self: LocalPlayer): Entity? {
        val level = self.level() as? ClientLevel ?: return null
        val best = level.entitiesForRendering()
            .filter { isWanted(self, it) && isInRange(self, it, EXTRA_RANGE) && isInView(self, it) }
            .minByOrNull { entity ->
                when (Aura.sorting.value) {
                    AuraSorting.DISTANCE -> self.distanceTo(entity)
                    AuraSorting.CROSSHAIR -> yawDifference(self, entity)
                    AuraSorting.HEALTH -> health(entity)
                }
            }
        val isNamed = best != null && best !is Player && best.hasCustomName()
        return if (isNamed && AuraTargets.ignoreNamed.value) null else best
    }

    fun health(entity: Entity): Float {
        return if (entity is LivingEntity) entity.health + entity.absorptionAmount else NOT_LIVING_HEALTH
    }

    // Measured from our eyes to the closest point of the hit box.
    fun isInRange(self: LocalPlayer, entity: Entity, extra: Double = 0.0): Boolean {
        val distance = distance(self, entity)
        val range = Aura.range.value + extra
        val wallRange = Aura.wallRange.value + extra
        return when {
            distance > maxOf(range, wallRange) -> false
            distance <= minOf(range, wallRange) -> true
            else -> distance <= if (canSee(self, entity)) range else wallRange
        }
    }

    // Yaw and pitch towards the closest point of the hit box, or null if we are inside of it.
    // This uses our exact eye position, as that is where the server thinks we are.
    fun rotationTo(self: LocalPlayer, entity: Entity): Pair<Float, Float>? {
        val eye = self.eyePosition
        val direction = closestPoint(eye, entity.boundingBox).subtract(eye)
        if (direction == Vec3.ZERO) return null
        val yaw = Math.toDegrees(atan2(direction.z, direction.x)).toFloat() - 90f
        val pitch = -Math.toDegrees(atan2(direction.y, direction.horizontalDistance())).toFloat()
        return yaw to pitch
    }

    fun isNaked(entity: LivingEntity): Boolean = ARMOR.all { entity.getItemBySlot(it).isEmpty }

    private fun isWanted(self: LocalPlayer, entity: Entity): Boolean {
        if (entity === self || entity is ThrownExperienceBottle || !entity.isAlive) return false
        if (entity is Player) {
            return AuraTargets.players.value && !CrystalRules.isFriend(self, entity) &&
                !(AuraTargets.ignoreNakeds.value && isNaked(entity))
        }
        return (AuraTargets.animals.value && isAnimal(entity)) ||
            (AuraTargets.hostiles.value && isHostile(entity)) ||
            (AuraTargets.neutrals.value && (entity is Piglin || entity is NeutralMob)) ||
            (AuraTargets.crystals.value && entity is EndCrystal) ||
            (AuraTargets.projectiles.value && entity is Projectile && entity.isAttackable)
    }

    private fun isAnimal(entity: Entity): Boolean {
        return entity is AbstractFish || entity is AgeableMob || entity is Squid || entity is Dolphin
    }

    private fun isHostile(entity: Entity): Boolean = when (entity) {
        is Enderman -> entity.isCreepy
        is ZombifiedPiglin -> isAttacking(entity)
        is Wolf -> !entity.isTame && entity.isAngry
        is NeutralMob -> entity.isAngry
        is AbstractPiglin -> entity.armPose in ATTACKING_POSES
        else -> entity is Enemy
    }

    // They lower their arms between hits, so remember it for a moment.
    private fun isAttacking(piglin: ZombifiedPiglin): Boolean {
        if (piglin.isAggressive) angerTimers.getOrPut(piglin) { CrystalTimer() }.restart()
        return angerTimers[piglin]?.passed(ANGER_TIME) == false
    }

    private fun distance(self: LocalPlayer, entity: Entity): Double {
        val boxes = if (entity is EnderDragon) entity.subEntities.map { it.boundingBox } else listOf(entity.boundingBox)
        return sqrt(boxes.minOf { it.distanceToSqr(self.eyePosition) })
    }

    private fun isInView(self: LocalPlayer, entity: Entity): Boolean {
        val (_, pitch) = rotationTo(self, entity) ?: return true
        return yawDifference(self, entity) <= Aura.fov.value && abs(self.xRot - pitch) <= Aura.fov.value
    }

    private fun yawDifference(self: LocalPlayer, entity: Entity): Float {
        val (yaw, _) = rotationTo(self, entity) ?: return 0f
        return Mth.degreesDifferenceAbs(self.yRot, yaw)
    }

    // Looks for the three closest corners at the bottom, in the middle and at the top.
    private fun canSee(self: LocalPlayer, entity: Entity): Boolean {
        val box = entity.boundingBox
        return listOf(box.minY, box.center.y, box.maxY).any { y ->
            listOf(
                Vec3(box.minX, y, box.minZ), Vec3(box.maxX, y, box.minZ),
                Vec3(box.minX, y, box.maxZ), Vec3(box.maxX, y, box.maxZ)
            ).sortedBy { self.eyePosition.distanceToSqr(it) }.take(3).any { corner ->
                val context =
                    ClipContext(self.eyePosition, corner, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)
                self.level().clip(context).type == HitResult.Type.MISS
            }
        }
    }

    private fun closestPoint(from: Vec3, box: AABB) = Vec3(
        from.x.coerceIn(box.minX, box.maxX), from.y.coerceIn(box.minY, box.maxY), from.z.coerceIn(box.minZ, box.maxZ)
    )
}
