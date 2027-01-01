package dev.wings.mixin.render;

import dev.wings.client.module.modules.combat.CrystalRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCrystalRenderer.class)
public abstract class AutoCrystalRendererMixin {
    @Inject(
        method = "shouldRender(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void wing$hideHitCrystals(
        EndCrystal crystal, Frustum frustum, double x, double y, double z, float partialTicks,
        CallbackInfoReturnable<Boolean> cir
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && CrystalRenderer.INSTANCE.isHidden(crystal, player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;F)V",
        at = @At("RETURN")
    )
    private void wing$spinHitCrystals(EndCrystal crystal, EndCrystalRenderState state, float partialTicks, CallbackInfo ci) {
        if (CrystalRenderer.INSTANCE.isFading(crystal)) {
            state.ageInTicks += (crystal.tickCount + partialTicks) * 0.5F;
        }
    }
}
