package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Use the same body bank for the three modded wings. */
@Mixin(net.minecraft.client.renderer.entity.player.PlayerRenderer.class)
public class PlayerWingBankMixin {
    @ModifyExpressionValue(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At(value = "INVOKE", target = "Ljava/lang/Math;acos(D)D", remap = false))
    private double merlins_inferno$bank(double angle, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.client.player.AbstractClientPlayer player) {
        return WingsItem.bodyBank(player, angle);
    }

    /** The lean into a turn, on top of the pose: it swings with the turn and settles back with some inertia. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("RETURN"))
    private void merlins_inferno$lean(net.minecraft.client.player.AbstractClientPlayer player, com.mojang.blaze3d.vertex.PoseStack pose,
                                      float ageInTicks, float bodyRot, float partialTick, float scale,
                                      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!player.isFallFlying() || !WingsItem.usesModWings(player)) return;
        float degrees = dev.zsskayr.merlins_inferno.client.WingsBank.degrees(player, partialTick);
        float nod = dev.zsskayr.merlins_inferno.client.WingsBank.bodyPitchFraction(player, partialTick);
        if (nod != 0F) pose.translate(0F, 0F, dev.zsskayr.merlins_inferno.client.WingsBank.PITCH_SWING_SIGN * nod * 0.55F);
        if (degrees == 0F) return;
        float lean = dev.zsskayr.merlins_inferno.client.WingsBank.BODY_SIGN * degrees;
        // the body swings out of the line of flight, away from the way it is pointing, like a weight on a rope
        pose.translate(dev.zsskayr.merlins_inferno.client.WingsBank.SWING_SIGN * degrees / dev.zsskayr.merlins_inferno.client.WingsBank.MAX_DEGREES * 0.55F, 0F, 0F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(lean));
    }
}
