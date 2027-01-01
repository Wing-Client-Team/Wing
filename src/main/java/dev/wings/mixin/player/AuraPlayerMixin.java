package dev.wings.mixin.player;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.wings.client.module.modules.combat.Aura;
import dev.wings.client.module.modules.combat.AuraAttack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LocalPlayer.class)
public abstract class AuraPlayerMixin {
    // Goes around everything else here, so Auto Crystal can turn us somewhere else in between.
    @WrapMethod(method = "sendChanges")
    private void wing$aura(Operation<Void> original) {
        Aura.INSTANCE.onSend((LocalPlayer) (Object) this, original::call);
    }

    @ModifyArg(
        method = "sendPosition",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"
        )
    )
    private Packet<?> wing$auraLagBack(Packet<?> packet) {
        if (packet instanceof ServerboundMovePlayerPacket movement) {
            return AuraAttack.INSTANCE.adjustMovement((LocalPlayer) (Object) this, movement);
        }
        return packet;
    }
}
