package dev.wings.mixin.player;

import dev.wings.client.module.modules.movement.ElytraFly;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class ElytraFlyMoveMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 wing$elytraFly(Vec3 movement, MoverType moverType) {
        if (moverType == MoverType.SELF && (Object) this instanceof LocalPlayer player) {
            return ElytraFly.INSTANCE.adjustMovement(player, movement);
        }
        return movement;
    }
}
