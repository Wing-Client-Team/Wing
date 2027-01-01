package dev.wings.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wings.client.module.modules.render.BlockSelection;
import dev.wings.client.module.modules.render.BlockSelectionRenderer;
import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class BlockSelectionLevelRendererMixin {
    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void wing$renderCustomBlockOutline(
        PoseStack poseStack,
        SubmitNodeCollector collector,
        LevelRenderState levelRenderState,
        CallbackInfo ci
    ) {
        if (!BlockSelection.INSTANCE.getEnabled() || Freecam.INSTANCE.isActive()) {
            return;
        }

        BlockOutlineRenderState state = levelRenderState.blockOutlineRenderState;
        if (state == null) {
            return;
        }

        ci.cancel();
        BlockSelectionRenderer.INSTANCE.render(poseStack, collector, levelRenderState, state);
    }
}
