package dev.zsskayr.merlins_inferno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.zsskayr.merlins_inferno.client.pose.RiderPose;
import dev.zsskayr.merlins_inferno.client.pose.RiderStance;

/** Leans a Hyde's rider about the hips, and keeps the first person hand out of the pose. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererRiderMixin {
    @Inject(method = "renderHand", at = @At("HEAD"))
    private void merlins_inferno$handStarts(CallbackInfo ci) {
        RiderPose.firstPersonHand = true;
    }

    @Inject(method = "renderHand", at = @At("RETURN"))
    private void merlins_inferno$handEnds(CallbackInfo ci) {
        RiderPose.firstPersonHand = false;
    }

    /**
     * Here rather than on the render event, so the lean takes the model and its layers but not the name tag over it.
     * The model faces -z at this point.
     */
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("RETURN"))
    private void merlins_inferno$lean(AbstractClientPlayer player, PoseStack pose, float bob, float bodyYaw, float partialTick,
            float scale, CallbackInfo ci) {
        float lean = RiderPose.lean(player);
        if (lean == 0) return;
        // the hips' height over the feet: the model stands 1.501 blocks above its origin and is drawn at 15/16
        float hips = (1.501F - RiderStance.HIPS / 16) * 0.9375F;
        pose.translate(0, hips, 0);
        pose.mulPose(Axis.XP.rotation(-lean));
        pose.translate(0, -hips, 0);
    }
}
