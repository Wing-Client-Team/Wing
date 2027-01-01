package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class FreecamEntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void wing$turnFreecam(double yawDelta, double pitchDelta, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player
            && Freecam.INSTANCE.handleTurn(player, yawDelta, pitchDelta)) {
            ci.cancel();
        }
    }
}
