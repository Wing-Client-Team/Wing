package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class FreecamPlayerMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void wing$freezePlayerTravel(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && Freecam.INSTANCE.isActivePlayer(player)) {
            player.setDeltaMovement(Vec3.ZERO);
            ci.cancel();
        }
    }
}
