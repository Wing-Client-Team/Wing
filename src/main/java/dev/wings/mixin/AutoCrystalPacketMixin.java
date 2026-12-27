package dev.wings.mixin;

import dev.wings.client.module.modules.combat.AutoCrystal;
import dev.wings.client.module.modules.combat.CrystalConnection;
import dev.wings.client.module.modules.combat.CrystalState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(ClientPacketListener.class)
public abstract class AutoCrystalPacketMixin {
    @Shadow
    private ClientLevel level;

    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void wing$autoCrystalSpawn(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        // Players keep their id when they respawn.
        CrystalState.INSTANCE.getDeadIds().remove(packet.getId());
        Entity entity = this.level.getEntity(packet.getId());
        if (entity != null) {
            AutoCrystal.INSTANCE.onSpawn(entity);
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("RETURN"))
    private void wing$autoCrystalDeath(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(this.level);
        if (entity != null && packet.getEventId() == EntityEvent.DEATH) {
            CrystalState.INSTANCE.getDeadIds().add(entity.getId());
        }
    }

    @Inject(method = "handleSetTime", at = @At("RETURN"))
    private void wing$autoCrystalTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        CrystalConnection.INSTANCE.onTimePacket();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wing$autoCrystalCorrection(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        CrystalConnection.INSTANCE.onCorrection();
    }
}
