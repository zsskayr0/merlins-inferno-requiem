package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.zsskayr.merlins_inferno.client.pose.RiderPose;

/** Seats a Hyde's rider. At the tail of the pose, before the player model copies it onto sleeves and trousers. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelRiderMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void merlins_inferno$ride(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch, CallbackInfo ci) {
        RiderPose.apply((HumanoidModel<?>) (Object) this, entity);
    }
}
