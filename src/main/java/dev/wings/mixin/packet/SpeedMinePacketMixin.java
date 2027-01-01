package dev.wings.mixin.packet;

import dev.wings.client.module.modules.player.SpeedMineReply;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(ClientPacketListener.class)
public abstract class SpeedMinePacketMixin {
    @Inject(method = "handleBlockUpdate", at = @At("RETURN"))
    private void wing$speedMineBlock(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        SpeedMineReply.INSTANCE.onBlockUpdate(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("RETURN"))
    private void wing$speedMineBlocks(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        packet.runUpdates(SpeedMineReply.INSTANCE::onBlockUpdate);
    }
}
