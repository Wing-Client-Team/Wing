package dev.wings.mixin.packet;

import dev.wings.client.module.modules.combat.PlaceModules;
import dev.wings.client.shared.BlockBreaks;
import dev.wings.client.shared.PlacedBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(value = ClientPacketListener.class, priority = 950)
public abstract class BlockBreaksMixin {
    @Unique
    private static final String THREAD_CHECK =
        "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

    // Changed by the packet, and not free before.
    @Unique
    private final List<BlockPos> wing$solid = new ArrayList<>();

    @Shadow
    private ClientLevel level;

    @Inject(method = "handleBlockUpdate", at = @At(value = "INVOKE", target = THREAD_CHECK, shift = At.Shift.AFTER))
    private void wing$beforeUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        this.wing$solid.clear();
        this.wing$remember(packet.getPos());
    }

    @Inject(
        method = "handleChunkBlocksUpdate",
        at = @At(value = "INVOKE", target = THREAD_CHECK, shift = At.Shift.AFTER)
    )
    private void wing$beforeUpdates(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        this.wing$solid.clear();
        packet.runUpdates((pos, state) -> this.wing$remember(pos));
    }

    @Inject(method = "handleBlockUpdate", at = @At("RETURN"))
    private void wing$afterUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        this.wing$report();
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("RETURN"))
    private void wing$afterUpdates(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        this.wing$report();
    }

    @Inject(method = "handleBlockDestruction", at = @At("RETURN"))
    private void wing$mining(ClientboundBlockDestructionPacket packet, CallbackInfo ci) {
        BlockBreaks.INSTANCE.onProgress(packet.getId(), packet.getPos(), packet.getProgress());
    }

    @Unique
    private void wing$remember(BlockPos pos) {
        PlacedBlocks.INSTANCE.onBlockUpdate(pos);
        if (!this.level.getBlockState(pos).canBeReplaced()) {
            this.wing$solid.add(pos.immutable());
        }
    }

    @Unique
    private void wing$report() {
        this.wing$solid.removeIf(pos -> !this.level.getBlockState(pos).canBeReplaced());
        this.wing$solid.forEach(BlockBreaks.INSTANCE::onBroken);
        PlaceModules.INSTANCE.onBlockUpdate(this.level, this.wing$solid);
    }
}
