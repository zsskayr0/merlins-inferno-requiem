package dev.zsskayr.merlins_inferno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.util.RenderUtil;

import dev.zsskayr.merlins_inferno.client.pose.Bendable;
import dev.zsskayr.merlins_inferno.client.pose.BentGeometry;
import dev.zsskayr.merlins_inferno.client.pose.RiderStance;

/** Bends GeckoLib armour's arm, leg and boot bones with the limb of the model wearing it. */
@Mixin(value = GeoArmorRenderer.class, remap = false)
public abstract class GeoArmorBendMixin {
    @Shadow protected HumanoidModel<?> baseModel;
    @Shadow protected GeoBone rightArm;
    @Shadow protected GeoBone leftArm;
    @Shadow protected GeoBone rightLeg;
    @Shadow protected GeoBone leftLeg;
    @Shadow protected GeoBone rightBoot;
    @Shadow protected GeoBone leftBoot;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/Item;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIII)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void merlins_inferno$bendLimb(PoseStack pose, Item item, GeoBone bone, RenderType renderType,
            MultiBufferSource bufferSource, VertexConsumer buffer, boolean reRender, float partialTick, int light, int overlay,
            int color, CallbackInfo ci) {
        if (baseModel == null) return;
        ModelPart part = bone == rightArm ? baseModel.rightArm : bone == leftArm ? baseModel.leftArm
                : bone == rightLeg || bone == rightBoot ? baseModel.rightLeg
                : bone == leftLeg || bone == leftBoot ? baseModel.leftLeg : null;
        if (part == null) return;
        Bendable bent = (Bendable) (Object) part;
        float bend = bent.merlins_inferno$bend();
        if (bend == 0) return;
        ci.cancel();

        // the joint in model space: the shoulder sits 22 pixels up, the hip 12
        boolean arm = bone == rightArm || bone == leftArm;
        float joint = (arm ? 22 - RiderStance.ELBOW : 12 - RiderStance.KNEE) / 16;

        GeoRenderer renderer = (GeoRenderer) (Object) this;
        pose.pushPose();
        RenderUtil.prepMatrixForBone(pose, bone);
        buffer = renderer.checkAndRefreshBuffer(reRender, buffer, bufferSource, renderType);
        BentGeometry.bone(pose, bone, buffer, light, overlay, color, bend, joint);
        pose.popPose();
    }
}
