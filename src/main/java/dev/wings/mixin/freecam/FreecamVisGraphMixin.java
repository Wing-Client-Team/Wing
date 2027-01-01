package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VisGraph.class)
public abstract class FreecamVisGraphMixin {
    @Inject(method = "setOpaque", at = @At("HEAD"), cancellable = true)
    private void wing$disableChunkOcclusionForFreecam(BlockPos pos, CallbackInfo ci) {
        if (Freecam.INSTANCE.isActive()) {
            ci.cancel();
        }
    }
}
