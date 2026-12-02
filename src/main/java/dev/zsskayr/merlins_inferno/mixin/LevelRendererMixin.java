package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.client.TiledLines;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A block changed on the client: the cached halves of Tiled Porcelain's lines through it may be wrong now (see {@link TiledLines}). */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(method = "blockChanged", at = @At("HEAD"))
    private void merlins_inferno$forgetTiledLines(BlockGetter level, BlockPos pos, BlockState oldState, BlockState newState,
            int flags, CallbackInfo ci) {
        TiledLines.blockChanged(pos);
    }
}
