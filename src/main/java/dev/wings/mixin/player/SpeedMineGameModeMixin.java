package dev.wings.mixin.player;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.wings.client.module.modules.player.SpeedMine;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class SpeedMineGameModeMixin {
    @Shadow
    private int destroyDelay;

    @Shadow
    private boolean isDestroying;

    @Shadow
    private BlockPos destroyBlockPos;

    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void wing$speedMineClick(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (SpeedMine.INSTANCE.onClick(pos)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"))
    private void wing$beforeContinue(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (SpeedMine.INSTANCE.getEnabled()) {
            this.destroyDelay = 0;
            // Otherwise the game would go on with a block it stopped mining, without asking Speed Mine.
            if (!this.isDestroying) {
                this.destroyBlockPos = new BlockPos(-1, -1, -1);
            }
        }
    }

    // Letting go of the button would stop the block Speed Mine works on.
    @WrapWithCondition(
        method = "stopDestroyBlock",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private boolean wing$keepMining(ClientPacketListener connection, Packet<?> packet) {
        return SpeedMine.INSTANCE.getTarget() == null;
    }

    @Inject(
        method = "ensureHasSentCarriedItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V")
    )
    private void wing$slotChange(CallbackInfo ci) {
        SpeedMine.INSTANCE.onSlotChange();
    }
}
