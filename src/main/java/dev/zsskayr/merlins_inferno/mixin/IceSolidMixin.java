package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceSolid;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game knows only one box to an entity: a Boreal's ice is many, and stops what is left of a way after all blocks have. */
@Mixin(Entity.class)
abstract class IceSolidMixin {
    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 merlins_inferno$ice(Vec3 went) { return IceSolid.stopped((Entity) (Object) this, went); }
}
