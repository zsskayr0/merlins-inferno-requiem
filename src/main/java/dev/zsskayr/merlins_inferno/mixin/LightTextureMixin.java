package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.zsskayr.merlins_inferno.client.LavaSight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Hell Sight lifts the dark part of the way night vision does, in the Nether and the Oblivion (see
 * {@link LavaSight#darkSight}). Only the light map is told so: the player has no night vision effect, and the haze
 * keeps its colour.
 */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean merlins_inferno$darkSight(LocalPlayer player, Holder<MobEffect> effect, Operation<Boolean> original) {
        return original.call(player, effect) || effect == MobEffects.NIGHT_VISION && LavaSight.darkSight() > 0;
    }

    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float merlins_inferno$darkSightScale(LivingEntity entity, float partialTick, Operation<Float> original) {
        float potion = entity.hasEffect(MobEffects.NIGHT_VISION) ? original.call(entity, partialTick) : 0;
        return Math.max(potion, LavaSight.darkSight());
    }
}
