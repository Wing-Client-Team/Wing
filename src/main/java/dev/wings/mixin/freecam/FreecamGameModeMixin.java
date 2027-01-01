package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class FreecamGameModeMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void wing$blockFreecamDropItem(LocalPlayer player, boolean dropAll, CallbackInfo ci) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }
}
