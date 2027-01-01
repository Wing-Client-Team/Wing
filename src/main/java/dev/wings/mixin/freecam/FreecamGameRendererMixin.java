package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class FreecamGameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void wing$hideFirstPersonHand(
        CameraRenderState cameraState,
        PlayerRenderState playerState,
        GpuTextureView texture,
        CallbackInfo ci
    ) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }
}
