package dev.wings.mixin.packet;

import dev.wings.client.shared.ServerState;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(ClientPacketListener.class)
public abstract class SharedPacketMixin {
    @Inject(method = "handleSetTime", at = @At("RETURN"))
    private void wing$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
        ServerState.INSTANCE.onTimePacket();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wing$correction(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        ServerState.INSTANCE.onCorrection();
    }
}
