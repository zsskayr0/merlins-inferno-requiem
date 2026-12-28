package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever wears a Moss Mantle goes through webs and bushes unslowed. */
@Mixin(Player.class)
public abstract class MantlePlayerMixin {
    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void merlins_inferno$through(BlockState state, Vec3 by, CallbackInfo told) {
        if (!MossMantleItem.worn((Player) (Object) this).isEmpty()) told.cancel();
    }
}
