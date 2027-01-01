package dev.wings.mixin.packet;

import dev.wings.client.shared.Attacks;
import dev.wings.client.shared.PacketQueue;
import dev.wings.client.shared.PlaceLimit;
import dev.wings.client.shared.ServerMovement;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class SharedSendMixin {
    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void wing$holdPacket(Packet<?> packet, CallbackInfo ci) {
        Attacks.INSTANCE.onSend(packet);
        if (PacketQueue.INSTANCE.keep(packet)) {
            ci.cancel();
        } else {
            ServerMovement.INSTANCE.onSent(packet);
            PlaceLimit.INSTANCE.onSent(packet);
        }
    }
}
