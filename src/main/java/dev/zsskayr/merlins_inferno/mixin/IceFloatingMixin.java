package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceSolid;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whoever stands on a Boreal's ice does not float, though there is no block about them. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class IceFloatingMixin {
    @ModifyReturnValue(method = "noBlocksAround", at = @At("RETURN"))
    private boolean merlins_inferno$onIce(boolean floats, Entity self) { return floats && !IceSolid.under(self); }
}
