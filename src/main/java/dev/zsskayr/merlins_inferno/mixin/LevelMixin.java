package dev.zsskayr.merlins_inferno.mixin;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.zsskayr.merlins_inferno.event.CircleLockedBlocks;
import dev.zsskayr.merlins_inferno.portal.EvergardenDimension;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.DayCycle;

/**
 * The Evergarden's day is twice as long as its night. A dimension type has no day length in 1.21.1 and the day time
 * itself belongs to the whole world, so only what the sky shows is bent, on both sides: the sun's angle is read from
 * {@link DayCycle#skyTime}. Sky light, mob burning, beds and clocks all follow that angle. Every other
 * dimension keeps the vanilla answer.
 *
 * <p>Circle-locked blocks are not destroyed by anything that asks the level itself, see {@link CircleLockedBlocks}.
 */
@Mixin(Level.class)
public abstract class LevelMixin implements LevelTimeAccess {
    @Shadow
    public abstract ResourceKey<Level> dimension();

    @Override
    public float getTimeOfDay(float partialTick) {
        long dayTime = this.dayTime();
        return this.dimensionType().timeOfDay(this.dimension() == EvergardenDimension.LEVEL ? DayCycle.skyTime(dayTime) : dayTime);
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$circleLock(BlockPos pos, boolean drop, @Nullable Entity entity, int recursion, CallbackInfoReturnable<Boolean> cir) {
        Level level = (Level) (Object) this;
        if (CircleLockedBlocks.isLocked(level.getBlockState(pos), level)) {
            cir.setReturnValue(false);
        }
    }
}
