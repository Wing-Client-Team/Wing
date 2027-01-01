package dev.wings.mixin.packet;

import dev.wings.client.module.modules.combat.Aura;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class AuraPacketMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private void wing$auraAttack(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ServerboundAttackPacket) {
            Aura.INSTANCE.onAttack();
        }
    }
}
