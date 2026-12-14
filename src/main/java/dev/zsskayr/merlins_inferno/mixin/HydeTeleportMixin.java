package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeFollow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class HydeTeleportMixin {
    @Shadow public ServerPlayer player;

    // Commands, pearls and mod teleports converge here. Process after the destination level has settled.
    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("RETURN"))
    private void merlins_inferno$notifyFollowers(CallbackInfo ci) {
        HydeFollow.teleported(player);
    }
}
