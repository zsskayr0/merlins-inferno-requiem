package dev.zsskayr.merlins_inferno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.zsskayr.merlins_inferno.client.pose.Bendable;

/** A held item goes round the elbow with the hand holding it. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandBendMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void merlins_inferno$afterHand(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
            PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        merlins_inferno$followElbow(arm, pose);
    }

    private void merlins_inferno$followElbow(HumanoidArm arm, PoseStack pose) {
        if (!(((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model)) return;
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        Bendable bent = (Bendable) (Object) part;
        if (bent.merlins_inferno$bend() == 0) return;
        float joint = bent.merlins_inferno$joint() / 16;
        pose.translate(0, joint, 0);
        pose.mulPose(Axis.XP.rotation(bent.merlins_inferno$bend()));
        pose.translate(0, -joint, 0);
    }
}
