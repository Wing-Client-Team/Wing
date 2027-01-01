package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.PlaceModules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The server tells us when we are done, so this also happens on the client.
@Mixin(LivingEntity.class)
public abstract class PlaceEatMixin {
    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void wing$placeEat(CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer self) {
            PlaceModules.INSTANCE.onEat(self);
        }
    }
}
