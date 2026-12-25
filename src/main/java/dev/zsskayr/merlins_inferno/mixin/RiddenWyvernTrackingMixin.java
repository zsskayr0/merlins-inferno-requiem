package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A wyvern outflies the land that is sent to its rider: over a chunk still on its way to them it would be taken out from under them, and given back a moment later. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public class RiddenWyvernTrackingMixin {
    @Shadow @Final Entity entity;

    @WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;isChunkTracked(Lnet/minecraft/server/level/ServerPlayer;II)Z"))
    private boolean merlins_inferno$keepsItsRider(ChunkMap map, ServerPlayer player, int x, int z, Operation<Boolean> tracked) {
        return tracked.call(map, player, x, z) || entity instanceof WyvernEntity && player.getVehicle() == entity;
    }
}
