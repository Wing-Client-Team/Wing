package dev.wings.mixin;

import dev.wings.client.shared.Shared;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The order makes this run before all modules, and after all of them once the server was told.
@Mixin(LocalPlayer.class)
public abstract class SharedPlayerMixin {
    @Inject(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift = At.Shift.AFTER),
        order = 500
    )
    private void wing$startTick(CallbackInfo ci) {
        Shared.INSTANCE.startTick((LocalPlayer) (Object) this);
    }

    @Inject(method = "sendChanges", at = @At("HEAD"), order = 500)
    private void wing$beforeSend(CallbackInfo ci) {
        Shared.INSTANCE.beforeSend((LocalPlayer) (Object) this);
    }

    @Inject(method = "sendChanges", at = @At("RETURN"), order = 1500)
    private void wing$afterSend(CallbackInfo ci) {
        Shared.INSTANCE.afterSend((LocalPlayer) (Object) this);
    }
}
