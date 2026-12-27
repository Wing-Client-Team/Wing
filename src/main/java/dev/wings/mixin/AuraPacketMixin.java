package dev.wings.mixin;

import dev.wings.client.module.modules.combat.Aura;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class AuraPacketMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private void wing$auraPunch(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ServerboundPunchPacket) {
            Aura.INSTANCE.onPunch();
        }
    }
}
