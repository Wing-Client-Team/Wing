package dev.wings.mixin.player;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wings.client.module.modules.combat.AutoTotem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class AutoTotemFrameMixin {
    // The only int at this point is the number of ticks this frame is about to run.
    @Inject(
        method = "runTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V", shift = At.Shift.AFTER)
    )
    private void wing$autoTotemFrame(boolean advanceGameTime, CallbackInfo ci, @Local int ticks) {
        AutoTotem.INSTANCE.onFrame(ticks > 0);
    }
}
