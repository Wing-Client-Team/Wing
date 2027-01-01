package dev.wings.mixin.zoom;

import dev.wings.client.module.modules.render.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

    // Decrease sensitivity when zooming in further, increase when zooming out
@Mixin(MouseHandler.class)
public class ZoomSensitivityMixin {
    @Redirect(
        method = "turnPlayer",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
        )
    )
    private void wing$scaleZoomSensitivity(LocalPlayer player, double deltaX, double deltaY) {
        double multiplier = Zoom.INSTANCE.sensitivityMultiplier();
        player.turn(deltaX * multiplier, deltaY * multiplier);
    }
}
