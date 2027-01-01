package dev.wings.mixin.packet;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.wings.client.module.modules.combat.CriticalsJump;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class CriticalsMotionMixin {
    @ModifyExpressionValue(
        method = "handleSetEntityMotion",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundSetEntityMotionPacket;movement()Lnet/minecraft/world/phys/Vec3;")
    )
    private Vec3 wing$criticalsJump(Vec3 movement, ClientboundSetEntityMotionPacket packet, @Local Entity entity) {
        return entity instanceof LocalPlayer self ? CriticalsJump.INSTANCE.remove(self, movement) : movement;
    }
}
