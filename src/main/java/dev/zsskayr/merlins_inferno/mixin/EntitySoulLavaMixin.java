package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.zsskayr.merlins_inferno.registry.ModFluids;

/**
 * NeoForge answers isInLava() and the LAVA tag lookups from the vanilla lava fluid type only, so an entity in Soul Lava
 * walked as if on land and mobs never tried to float. Soul Lava counts as lava for all of them.
 */
@Mixin(Entity.class)
public abstract class EntitySoulLavaMixin {
    @Shadow protected boolean firstTick;

    private double merlins_inferno$soulLavaDepth() {
        return ((Entity) (Object) this).getFluidTypeHeight(ModFluids.SOUL_LAVA_TYPE.get());
    }

    @Inject(method = "isInLava", at = @At("RETURN"), cancellable = true)
    private void merlins_inferno$soulLavaIsLava(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && !firstTick && merlins_inferno$soulLavaDepth() > 0.0D) cir.setReturnValue(true);
    }

    @Inject(method = "getFluidHeight", at = @At("RETURN"), cancellable = true)
    private void merlins_inferno$soulLavaHeight(TagKey<Fluid> tag, CallbackInfoReturnable<Double> cir) {
        if (tag == FluidTags.LAVA) cir.setReturnValue(Math.max(cir.getReturnValueD(), merlins_inferno$soulLavaDepth()));
    }

    @Inject(method = "isEyeInFluid", at = @At("RETURN"), cancellable = true)
    private void merlins_inferno$soulLavaEyes(TagKey<Fluid> tag, CallbackInfoReturnable<Boolean> cir) {
        if (tag == FluidTags.LAVA && !cir.getReturnValueZ() && ((Entity) (Object) this).isEyeInFluidType(ModFluids.SOUL_LAVA_TYPE.get())) cir.setReturnValue(true);
    }
}
