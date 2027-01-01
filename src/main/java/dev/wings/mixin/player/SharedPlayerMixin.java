package dev.wings.mixin.player;

import dev.wings.client.shared.ServerMovement;
import dev.wings.client.shared.Shared;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The order makes this run before all modules, and after all of them once the server was told.
@Mixin(LocalPlayer.class)
public abstract class SharedPlayerMixin {
    @Inject(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V", shift = At.Shift.AFTER),
        order = 500
    )
    private void wing$startTick(CallbackInfo ci) {
        Shared.INSTANCE.startTick((LocalPlayer) (Object) this);
    }

    @Inject(method = "sendChanges", at = @At("HEAD"), order = 500)
    private void wing$beforeSend(CallbackInfo ci) {
        Shared.INSTANCE.beforeSend((LocalPlayer) (Object) this);
    }

    @ModifyArg(
        method = "sendPosition",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"
        ),
        order = 500
    )
    private Packet<?> wing$adjustMovement(Packet<?> packet) {
        if (packet instanceof ServerboundMovePlayerPacket movement) {
            return ServerMovement.INSTANCE.adjust((LocalPlayer) (Object) this, movement);
        }
        return packet;
    }

    @Inject(method = "sendChanges", at = @At("RETURN"), order = 1500)
    private void wing$afterSend(CallbackInfo ci) {
        Shared.INSTANCE.afterSend((LocalPlayer) (Object) this);
    }
}
