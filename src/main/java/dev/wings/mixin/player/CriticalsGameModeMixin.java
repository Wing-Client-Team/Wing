package dev.wings.mixin.player;

import dev.wings.client.module.modules.combat.Criticals;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class CriticalsGameModeMixin {
    @Shadow
    private int destroyDelay;

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void wing$criticalsAttack(Player player, Entity target, CallbackInfo ci) {
        if (player instanceof LocalPlayer self && Criticals.INSTANCE.onAttack(self, target)) {
            if (self.getAbilities().instabuild) {
                this.destroyDelay = 5;
            }
            ci.cancel();
        }
    }
}
