package dev.wings.mixin.zoom;

import dev.wings.client.module.modules.render.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class ZoomScrollMixin {
    // When the Zoom module is enabled, scrolling zooms bothways
    // instead of scrolling thru the inventory hotbars
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void wing$scrollZoom(long window, double horizontal, double vertical, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() != null || client.gui.overlay() != null) {
            return;
        }

        if (Zoom.INSTANCE.handleScroll(vertical)) {
            ci.cancel();
        }
    }
}
