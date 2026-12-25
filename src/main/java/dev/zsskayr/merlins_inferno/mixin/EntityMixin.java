package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.zsskayr.merlins_inferno.client.EdenweedSight;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;

/**
 * Colours the glow outline The Sight puts on creatures: the outline takes its colour from the entity's team, and an entity
 * The Sight reveals for the local player gets the Sight's colour instead. Only asked on the client, when rendering the outline.
 */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getTeamColor", at = @At("RETURN"), cancellable = true)
    private void merlins_inferno$sightColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide && EdenweedSight.revealsEntity(self)) {
            cir.setReturnValue(EdenweedSight.outlineColor(self));
        }
    }

    /** A wyvern out of sight, and whoever is on it, are there for nobody but those on its back: no name over them, and nothing on a map. */
    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$unseen(net.minecraft.world.entity.player.Player looking, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if ((self instanceof WyvernEntity ? self : self.getVehicle()) instanceof WyvernEntity wyvern && wyvern.veiled())
            cir.setReturnValue(looking == null || looking.getVehicle() != wyvern);
    }

    /**
     * What cannot burn is never set alight, on either side: a full set of Ebony, and whoever rides a Krandal. Refusing the
     * damage alone left the flames drawn on them for as long as they stood in lava.
     */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setRemainingFireTicks", at = @At("HEAD"), argsOnly = true)
    private int merlins_inferno$neverAlight(int ticks) {
        return ticks > 0 && dev.zsskayr.merlins_inferno.event.EbonyArmorHandler.neverAlight((Entity) (Object) this) ? 0 : ticks;
    }
}
