package dev.wings.mixin.player;

import dev.wings.client.module.modules.player.SpeedMineState;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// On the client, only our own player places blocks this way.
@Mixin(BlockItem.class)
public abstract class SpeedMineBlockItemMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void wing$rememberShulkers(
        BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir
    ) {
        if (cir.getReturnValue() && context.getLevel().isClientSide() && state.getBlock() instanceof ShulkerBoxBlock) {
            SpeedMineState.INSTANCE.addShulker(context.getClickedPos().immutable());
        }
    }
}
