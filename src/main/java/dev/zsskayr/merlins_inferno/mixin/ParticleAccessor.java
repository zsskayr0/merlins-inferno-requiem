package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a particle was a tick ago, so that one born on the move is drawn moving from its first frame. */
@Mixin(Particle.class)
public interface ParticleAccessor {
    @Accessor("xo") void merlins_inferno$setXo(double x);
    @Accessor("yo") void merlins_inferno$setYo(double y);
    @Accessor("zo") void merlins_inferno$setZo(double z);
}
