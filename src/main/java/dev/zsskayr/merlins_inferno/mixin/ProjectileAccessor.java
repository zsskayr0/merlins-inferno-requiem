package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Has a projectile strike something that is in its way and has no box of its own: a wing held over somebody. */
@Mixin(Projectile.class)
public interface ProjectileAccessor {
    @Invoker("onHit") void merlins_inferno$strike(HitResult hit);
}
