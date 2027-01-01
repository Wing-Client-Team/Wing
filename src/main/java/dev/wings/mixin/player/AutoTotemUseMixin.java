package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.AutoTotem;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class AutoTotemUseMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void wing$autoTotemGapple(
        LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (AutoTotem.INSTANCE.onUseBlock(player, hand)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
