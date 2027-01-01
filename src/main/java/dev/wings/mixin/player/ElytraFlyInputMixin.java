package dev.wings.mixin.player;

import dev.wings.client.module.modules.movement.ElytraFly;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class ElytraFlyInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("RETURN"))
    private void wing$elytraInput(CallbackInfo ci) {
        Input keys = ElytraFly.INSTANCE.forcedInput(this.keyPresses);
        if (keys == null) {
            return;
        }
        this.keyPresses = keys;
        if (keys.forward()) {
            this.moveVector = new Vec2(this.moveVector.x, 1.0F).normalized();
        }
    }
}
