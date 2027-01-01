package dev.wings.mixin.player;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
    @Accessor("destroyProgress")
    float wing$destroyProgress();

    @Accessor("destroyProgress")
    void wing$setDestroyProgress(float progress);

    @Accessor("isDestroying")
    void wing$setDestroying(boolean destroying);

    @Accessor("destroyBlockPos")
    BlockPos wing$destroyBlockPos();

    @Invoker("ensureHasSentCarriedItem")
    void wing$ensureHasSentCarriedItem();

    @Invoker("startPrediction")
    void wing$startPrediction(ClientLevel level, PredictiveAction action);
}
