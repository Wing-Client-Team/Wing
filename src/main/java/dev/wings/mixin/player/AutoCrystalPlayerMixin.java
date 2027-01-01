package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.AutoCrystal;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class AutoCrystalPlayerMixin {
    @Inject(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift = At.Shift.AFTER)
    )
    private void wing$autoCrystal(CallbackInfo ci) {
        AutoCrystal.INSTANCE.beforeSend((LocalPlayer) (Object) this);
    }
}
