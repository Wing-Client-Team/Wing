package dev.wings.mixin.packet;

import dev.wings.client.module.modules.movement.ElytraFly;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ElytraFlyPacketMixin {
    // RETURN is only reached on the client thread, after the correction has been applied.
    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wing$elytraSetback(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        ElytraFly.INSTANCE.onServerCorrection();
    }
}
