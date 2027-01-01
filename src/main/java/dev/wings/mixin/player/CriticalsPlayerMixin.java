package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.Criticals;
import dev.wings.client.module.modules.combat.CriticalsMovement;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class CriticalsPlayerMixin {
    // Before the shared parts, as they look at what we want to change.
    @Inject(method = "sendChanges", at = @At("HEAD"), order = 400)
    private void wing$criticals(CallbackInfo ci) {
        Criticals.INSTANCE.beforeSend((LocalPlayer) (Object) this);
    }

    // Before anything else is sent, like hits that were held.
    @Inject(method = "sendChanges", at = @At("RETURN"), order = 400)
    private void wing$criticalsHit(CallbackInfo ci) {
        Criticals.INSTANCE.afterSend((LocalPlayer) (Object) this);
    }

    // After the shared parts changed the height, and before Aura moves us up.
    @ModifyArg(
        method = "sendPosition",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"
        ),
        order = 600
    )
    private Packet<?> wing$criticalsRotation(Packet<?> packet) {
        if (packet instanceof ServerboundMovePlayerPacket movement) {
            return CriticalsMovement.INSTANCE.adjust((LocalPlayer) (Object) this, movement);
        }
        return packet;
    }
}
