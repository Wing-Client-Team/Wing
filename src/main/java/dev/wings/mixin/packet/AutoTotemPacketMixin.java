package dev.wings.mixin.packet;

import dev.wings.client.module.modules.combat.AutoTotem;
import dev.wings.client.module.modules.combat.TotemInstant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// RETURN is only reached on the client thread, after the packet has been applied.
@Mixin(ClientPacketListener.class)
public abstract class AutoTotemPacketMixin {
    @Shadow
    private ClientLevel level;

    // HEAD is first reached on the network thread, before the packet is queued for the client thread.
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void wing$autoTotemInstant(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) {
            int entityId = ((EntityEventPacketAccessor) packet).wing$entityId();
            TotemInstant.INSTANCE.onEvent(entityId, packet.getEventId());
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("RETURN"))
    private void wing$autoTotemPop(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(this.level);
        if (entity != null && packet.getEventId() == EntityEvent.PROTECTED_FROM_DEATH) {
            AutoTotem.INSTANCE.onTotemPop(entity);
        }
    }

    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void wing$autoTotemSpawn(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        Entity entity = this.level.getEntity(packet.getId());
        if (entity != null) {
            AutoTotem.INSTANCE.onSpawn(entity);
        }
    }

    @Inject(method = "handlePlayerCombatKill", at = @At("RETURN"))
    private void wing$autoTotemDeath(ClientboundPlayerCombatKillPacket packet, CallbackInfo ci) {
        AutoTotem.INSTANCE.onDeath();
    }
}
