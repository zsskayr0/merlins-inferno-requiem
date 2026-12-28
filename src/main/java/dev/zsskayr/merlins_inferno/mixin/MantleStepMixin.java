package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever wears a Moss Mantle makes no sound of walking. Only the sound: the movement emission is left alone, as the
 * distance walked, and with it the view bobbing, is counted only while something is emitted.
 */
@Mixin(Entity.class)
public abstract class MantleStepMixin {
    @Inject(method = "walkingStepSound", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$quiet(BlockPos at, BlockState state, CallbackInfo told) {
        if ((Object) this instanceof Player player && !MossMantleItem.worn(player).isEmpty()) told.cancel();
    }
}
