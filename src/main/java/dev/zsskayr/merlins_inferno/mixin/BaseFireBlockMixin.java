package dev.zsskayr.merlins_inferno.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightFireBlock;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;

/**
 * Picks Witchlight Fire over Mire Soil or a Dawn Coal Block, the same way vanilla picks Soul Fire over soul soil. Flint and steel, fire charges,
 * dispensers and fire spread all ask this one method, so they all light the green fire there and nowhere else.
 */
@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin {
    @Inject(method = "getState", at = @At("HEAD"), cancellable = true)
    private static void merlins_inferno$witchlightFire(BlockGetter reader, BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (WitchlightFireBlock.canSurviveOnBlock(reader.getBlockState(pos.below()))) {
            cir.setReturnValue(WitchlightCollection.WITCHLIGHT_FIRE.get().defaultBlockState());
        }
    }
}
