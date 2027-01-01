package dev.wings.mixin.zoom;

import dev.wings.client.module.modules.render.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class ZoomModuleMixin {

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void wing$applyZoom(float partialTick, CallbackInfoReturnable<Float> cir) {
        // Zoom out animation after disabling the module
        Zoom.INSTANCE.updateSmoothing();
        float factor = Zoom.INSTANCE.currentZoomFactor();
        if (factor > 1.0f) {
            cir.setReturnValue(cir.getReturnValueF() / factor);
        }
    }
}
