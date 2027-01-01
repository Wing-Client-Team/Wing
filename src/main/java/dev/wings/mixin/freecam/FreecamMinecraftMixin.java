package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class FreecamMinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void wing$blockFreecamAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.INSTANCE.isActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void wing$blockFreecamContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void wing$blockFreecamUseItem(CallbackInfo ci) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void wing$blockFreecamPickBlock(CallbackInfo ci) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }
}
