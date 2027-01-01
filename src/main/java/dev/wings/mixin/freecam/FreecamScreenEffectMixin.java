package dev.wings.mixin.freecam;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class FreecamScreenEffectMixin {
    @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
    private static void wing$hideInWallBlockOverlay(
        Identifier atlasLocation,
        float u0,
        float v0,
        float u1,
        float v1,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int color,
        CallbackInfo ci
    ) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }
}
