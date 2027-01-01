package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.PlaceModules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Goes after Speed Mine, but before Auto Crystal.
@Mixin(value = LocalPlayer.class, priority = 950)
public abstract class PlacePlayerMixin {
    @Unique
    private double wing$heightBefore;

    @Inject(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift = At.Shift.AFTER)
    )
    private void wing$placeBlocks(CallbackInfo ci) {
        PlaceModules.INSTANCE.beforeSend((LocalPlayer) (Object) this);
    }

    @Inject(method = "move", at = @At("HEAD"))
    private void wing$rememberHeight(MoverType type, Vec3 delta, CallbackInfo ci) {
        this.wing$heightBefore = ((LocalPlayer) (Object) this).getY();
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void wing$placeMove(MoverType type, Vec3 delta, CallbackInfo ci) {
        PlaceModules.INSTANCE.onMove(((LocalPlayer) (Object) this).getY() - this.wing$heightBefore);
    }
}
