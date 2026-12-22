package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Epic Fight only spares teammates: the owner's swings also have to pass through their own Hyde. */
@org.spongepowered.asm.mixin.Pseudo
@Mixin(targets = "yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch", remap = false)
public class EpicFightPetHitMixin {
    @ModifyReturnValue(method = "isTargetInvulnerable", at = @At("RETURN"))
    private boolean merlins_inferno$spareOwnHyde(boolean invulnerable, Entity target) {
        Entity self = ((LivingEntityPatch<?>)(Object)this).getOriginal();
        return invulnerable || target instanceof CreatureMount hyde && self.getUUID().equals(hyde.getOwnerUUID());
    }
}
