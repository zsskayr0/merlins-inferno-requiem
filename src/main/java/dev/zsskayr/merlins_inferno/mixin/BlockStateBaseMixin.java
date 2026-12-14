package dev.zsskayr.merlins_inferno.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.event.CircleLockedBlocks;

/**
 * Circle-locked blocks report bedrock's hardness (-1) until Circle 3. Mods that break blocks without a player (Create drills,
 * AE2 annihilation planes, quarries) refuse anything with -1, as do pistons. See {@link CircleLockedBlocks}.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$circleLock(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (CircleLockedBlocks.isLocked((BlockState) (Object) this, level)) {
            cir.setReturnValue(-1.0F);
        }
    }
}
