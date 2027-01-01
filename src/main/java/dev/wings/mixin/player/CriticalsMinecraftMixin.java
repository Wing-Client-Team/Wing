package dev.wings.mixin.player;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.wings.client.module.modules.combat.Criticals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class CriticalsMinecraftMixin {
    // The punch would make the server forget how much the hit was charged, so it goes out with the hit.
    @WrapWithCondition(
        method = "startAttack",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private boolean wing$criticalsPunch(ClientPacketListener connection, Packet<?> packet) {
        return !Criticals.INSTANCE.takePunch();
    }
}
