package dev.wings.mixin;

import dev.wings.client.module.modules.combat.PlaceModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
// Goes before Auto Crystal, so the blocks are placed first.
@Mixin(value = ClientPacketListener.class, priority = 950)
public abstract class PlacePacketMixin {
    @Unique
    private static final String THREAD_CHECK =
        "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

    @Unique
    private Vec3 wing$positionBefore = Vec3.ZERO;

    @Shadow
    private ClientLevel level;

    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void wing$placeSpawn(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        Entity entity = this.level.getEntity(packet.getId());
        if (entity != null) {
            PlaceModules.INSTANCE.onSpawn(this.level, entity);
        }
    }

    @Inject(method = "handleBlockUpdate", at = @At("RETURN"))
    private void wing$placeBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        PlaceModules.INSTANCE.onBlockUpdate(this.level, packet.getPos());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("RETURN"))
    private void wing$placeBlockUpdates(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        PlaceModules.INSTANCE.onBlockUpdate(this.level, null);
    }

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE", target = THREAD_CHECK, shift = At.Shift.AFTER))
    private void wing$rememberPosition(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null) {
            this.wing$positionBefore = self.position();
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wing$placeMoved(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null) {
            PlaceModules.INSTANCE.onMovedByServer(self, this.wing$positionBefore);
        }
    }

    @Inject(method = "handleRespawn", at = @At("RETURN"))
    private void wing$placeRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        PlaceModules.INSTANCE.onRespawn();
    }

    @Inject(
        method = "handleOpenScreen",
        at = @At(value = "INVOKE", target = THREAD_CHECK, shift = At.Shift.AFTER),
        cancellable = true
    )
    private void wing$placeCloseScreen(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null && PlaceModules.INSTANCE.closeScreen(self, packet.getContainerId())) {
            ci.cancel();
        }
    }
}
