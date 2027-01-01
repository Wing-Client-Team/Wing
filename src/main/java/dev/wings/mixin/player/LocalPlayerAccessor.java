package dev.wings.mixin.player;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// What the server was last told.
@Mixin(LocalPlayer.class)
public interface LocalPlayerAccessor {
    @Accessor("wasSprinting")
    boolean wing$wasSprinting();

    @Accessor("wasSprinting")
    void wing$setWasSprinting(boolean sprinting);

    @Accessor("positionReminder")
    void wing$setPositionReminder(int ticks);

    @Accessor("yRotLast")
    float wing$getLastSentYaw();

    @Accessor("yRotLast")
    void wing$setLastSentYaw(float yaw);

    @Accessor("xRotLast")
    float wing$getLastSentPitch();

    @Accessor("xRotLast")
    void wing$setLastSentPitch(float pitch);
}
