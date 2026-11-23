package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import dev.zsskayr.merlins_inferno.portal.EvergardenDimension;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.DayCycle;

/**
 * The Evergarden's day is twice as long as its night. A dimension type has no day length in 1.21.1 and the day time
 * itself belongs to the whole world, so only what the sky shows is bent, on both sides: the sun's angle is read from
 * {@link DayCycle#skyTime}. Sky light, mob burning, beds and clocks all follow that angle. Every other
 * dimension keeps the vanilla answer.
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
}
