package dev.wings.mixin;

import dev.wings.client.shared.ServerState;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Runs on the network thread. In singleplayer, the server has a connection too.
@Mixin(Connection.class)
public abstract class SharedConnectionMixin {
    @Shadow
    @Final
    private PacketFlow receiving;

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void wing$received(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        if (this.receiving == PacketFlow.CLIENTBOUND) {
            ServerState.INSTANCE.onReceive();
        }
    }
}
