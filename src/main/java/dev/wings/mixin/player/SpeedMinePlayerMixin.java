package dev.wings.mixin.player;

import dev.wings.client.module.modules.player.SpeedMine;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The lower priority number makes Speed Mine go before Auto Crystal.
@Mixin(value = LocalPlayer.class, priority = 900)
public abstract class SpeedMinePlayerMixin {
    @Inject(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift = At.Shift.AFTER)
    )
    private void wing$speedMine(CallbackInfo ci) {
        SpeedMine.INSTANCE.beforeMove((LocalPlayer) (Object) this);
    }

    @Inject(method = "sendChanges", at = @At("RETURN"))
    private void wing$speedMineAfterMove(CallbackInfo ci) {
        SpeedMine.INSTANCE.afterMove((LocalPlayer) (Object) this);
    }
}
