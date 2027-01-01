package dev.wings.mixin.player;

import dev.wings.client.module.modules.movement.AutoSneak;
import dev.wings.client.module.modules.movement.Twerk;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void wing$autoSneak(CallbackInfo ci) {
        if (!AutoSneak.INSTANCE.getEnabled() && !Twerk.INSTANCE.isForcingSneak()) {
            return;
        }
        ClientInput input = (ClientInput) (Object) this;
        Input keys = input.keyPresses;
        if (keys.shift()) {
            return;
        }
        input.keyPresses = new Input(
            keys.forward(),
            keys.backward(),
            keys.left(),
            keys.right(),
            keys.jump(),
            true,
            keys.sprint()
        );
    }
}
