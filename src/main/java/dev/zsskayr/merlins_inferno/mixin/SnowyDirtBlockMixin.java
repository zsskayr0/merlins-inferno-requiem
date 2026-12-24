package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.block.WildGrassBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Soil under a snowy wild grass keeps its snowy sides, as under a snow layer. */
@Mixin(SnowyDirtBlock.class)
public class SnowyDirtBlockMixin {
    @Inject(method = "isSnowySetting", at = @At("HEAD"), cancellable = true)
    private static void merlins_inferno$snowyGrass(BlockState above, CallbackInfoReturnable<Boolean> result) {
        if (WildGrassBlock.isSnowy(above)) result.setReturnValue(true);
    }
}
