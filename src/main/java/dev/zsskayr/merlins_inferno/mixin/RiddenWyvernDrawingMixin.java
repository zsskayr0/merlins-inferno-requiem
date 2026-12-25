package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Nothing is drawn in land that has not come yet; the wyvern this player is on, which gets there first, and whoever is on it are. */
@Mixin(LevelRenderer.class)
public class RiddenWyvernDrawingMixin {
    @Unique private boolean merlins_inferno$ours;

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z"))
    private boolean merlins_inferno$draws(EntityRenderDispatcher all, Entity entity, Frustum view, double x, double y, double z, Operation<Boolean> seen) {
        var player = Minecraft.getInstance().player;
        merlins_inferno$ours = player != null && player.getVehicle() instanceof WyvernEntity wyvern && (entity == wyvern || entity.getVehicle() == wyvern);
        return seen.call(all, entity, view, x, y, z) || merlins_inferno$ours;
    }
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiled(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean merlins_inferno$overNothing(LevelRenderer self, BlockPos at, Operation<Boolean> made) { return merlins_inferno$ours || made.call(self, at); }
}
