package dev.wings.mixin.packet;

import dev.wings.client.module.modules.combat.Criticals;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class CriticalsPacketMixin {
    // After the shared parts, as they stop packets that are held for later.
    @Inject(method = "send", at = @At("HEAD"), order = 1500)
    private void wing$criticalsPacket(Packet<?> packet, CallbackInfo ci) {
        Criticals.INSTANCE.beforePacket(packet);
    }
}
