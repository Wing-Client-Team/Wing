package dev.wings.mixin.freecam;

import dev.wings.client.module.modules.render.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class FreecamCameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;prepareCullFrustum()V",
            shift = At.Shift.BEFORE
        )
    )
    private void wing$applyFreecamTransform(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!Freecam.INSTANCE.isActive()) {
            return;
        }

        Camera camera = (Camera) (Object) this;
        float partialTicks = camera.getCameraEntityPartialTicks(deltaTracker);
        setRotation(Freecam.INSTANCE.renderYaw(), Freecam.INSTANCE.renderPitch());
        setPosition(Freecam.INSTANCE.renderPosition(partialTicks));
        this.detached = true;
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void wing$extractFreecamRenderState(
        CameraRenderState state,
        DeltaTracker deltaTracker,
        CallbackInfo ci
    ) {
        if (Freecam.INSTANCE.isActive()) {
            state.isFirstPerson = false;
            // Keep chunks visible even when the freecam camera is inside a solid block.
            state.smartCull = false;
        }
    }
}
