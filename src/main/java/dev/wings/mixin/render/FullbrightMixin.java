package dev.wings.mixin.render;

import dev.wings.client.module.modules.render.Fullbright;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lightmap.class)
public class FullbrightMixin {
    private static final float brightness = 100.0f;

    @Inject(method = "render", at = @At("HEAD"))
    private void wing$applyFullbright(LightmapRenderState state, CallbackInfo ci) {
        if (Fullbright.INSTANCE.getEnabled()) {
            state.brightness = brightness;
        }
    }
}
