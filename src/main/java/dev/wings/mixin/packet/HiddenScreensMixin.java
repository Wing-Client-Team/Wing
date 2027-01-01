package dev.wings.mixin.packet;

import dev.wings.client.shared.HiddenScreens;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(ClientPacketListener.class)
public abstract class HiddenScreensMixin {
    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void wing$hiddenContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        HiddenScreens.INSTANCE.onContent(packet);
    }

    @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
    private void wing$hiddenSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        HiddenScreens.INSTANCE.onSlot(packet);
    }
}
