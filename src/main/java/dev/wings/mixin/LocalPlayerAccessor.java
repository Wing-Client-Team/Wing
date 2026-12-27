package dev.wings.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// What the server was last told about sprinting, and how long ago it was told the position.
@Mixin(LocalPlayer.class)
public interface LocalPlayerAccessor {
    @Accessor("wasSprinting")
    boolean wing$wasSprinting();

    @Accessor("wasSprinting")
    void wing$setWasSprinting(boolean sprinting);

    @Accessor("positionReminder")
    void wing$setPositionReminder(int ticks);
}
