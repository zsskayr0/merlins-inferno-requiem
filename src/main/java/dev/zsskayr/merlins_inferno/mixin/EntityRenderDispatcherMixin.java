package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.zsskayr.merlins_inferno.client.SoulFire;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernUnseen;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entities burning from Soul Lava show blue flames in the world, and those on an unseen wyvern show nothing. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    /** Whoever rides a wyvern that is out of sight leaves nothing behind for the others to see, not even a shadow. */
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$unseen(Entity entity, Frustum view, double x, double y, double z, CallbackInfoReturnable<Boolean> told) {
        if (entity.getVehicle() instanceof WyvernEntity wyvern && WyvernUnseen.hidden(wyvern)) told.setReturnValue(false);
        else if (entity != net.minecraft.client.Minecraft.getInstance().player && dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem.hides(entity)) told.setReturnValue(false);
    }

    @ModifyExpressionValue(method = "renderFlame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/model/Material;sprite()Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;", ordinal = 0))
    private TextureAtlasSprite merlins_inferno$soulFire0(TextureAtlasSprite original, @Local(argsOnly = true) Entity entity) {
        return SoulFire.burning(entity) ? SoulFire.sprite(0) : original;
    }

    @ModifyExpressionValue(method = "renderFlame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/model/Material;sprite()Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;", ordinal = 1))
    private TextureAtlasSprite merlins_inferno$soulFire1(TextureAtlasSprite original, @Local(argsOnly = true) Entity entity) {
        return SoulFire.burning(entity) ? SoulFire.sprite(1) : original;
    }
}
