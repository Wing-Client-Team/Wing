package dev.wings.mixin;

import dev.wings.client.module.modules.combat.CrystalPackets;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class AutoCrystalSendMixin {
    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void wing$holdPacket(Packet<?> packet, CallbackInfo ci) {
        if (CrystalPackets.INSTANCE.keep(packet)) {
            ci.cancel();
        }
    }
}
