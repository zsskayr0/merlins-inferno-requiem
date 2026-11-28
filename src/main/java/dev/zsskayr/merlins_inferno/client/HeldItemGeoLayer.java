package dev.zsskayr.merlins_inferno.client;

import java.util.function.Supplier;

import javax.annotation.Nullable;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws the main-hand item of a Cultist or a Templar in the right hand, held like a player holds one.
 * <p>
 * This is a whole-model layer, not a per-bone one ({@code BlockAndItemGeoLayer}): the item is drawn once the entire body is in
 * the buffer. A per-bone layer draws the item in the middle of the model, which swaps the {@link RenderType} under the entity's
 * buffer; with a glowing outline (Epic Fight's target outliner) that buffer is a pair of consumers, and the rest of the body
 * was lost. The hand bone's pose is read back from GeckoLib's tracked matrices instead.
 * <p>
 * The item frame is the same one the per-bone layer used: the bone's pivot, turned by its rotation, then the player-hand chain
 * ({@code Rz 180}, {@code Rx -90}, {@code Ry 180}, {@code (1/16, 1/8, -5/8)}) with a per-model vertical correction that moves
 * the grip from the bone's pivot to the shoulder that vanilla's offsets start from.
 */
public class HeldItemGeoLayer<T extends LivingEntity & GeoAnimatable> extends GeoRenderLayer<T> {
    private final String handBone;
    private final double gripShift;
    private final Supplier<Matrix4f> modelTranslations;

    /**
     * @param handBone          the bone the item hangs from
     * @param gripShift         vertical shift in blocks applied in the bone's frame, before the player-hand chain
     * @param modelTranslations the renderer's model-space origin matrix (GeckoLib keeps it protected)
     */
    public HeldItemGeoLayer(GeoRenderer<T> renderer, String handBone, double gripShift, Supplier<Matrix4f> modelTranslations) {
        super(renderer);
        this.handBone = handBone;
        this.gripShift = gripShift;
        this.modelTranslations = modelTranslations;
    }

    @Override
    public void render(PoseStack poseStack, T entity, BakedGeoModel model, @Nullable RenderType renderType,
            MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (buffer == null) {
            return;
        }
        ItemStack stack = entity.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        GeoBone bone = model.getBone(this.handBone).orElse(null);
        if (bone == null) {
            return;
        }
        if (!bone.isTrackingMatrices()) {
            // GeckoLib only records bone matrices once asked; they exist from the next frame on.
            bone.setTrackingMatrices(true);
            return;
        }
        // The bone's pose in world terms is modelOrigin * modelSpaceMatrix; express it relative to the stack's current pose.
        Matrix4f toBone = new Matrix4f(poseStack.last().pose()).invert()
                .mul(this.modelTranslations.get())
                .mul(bone.getModelSpaceMatrix());

        poseStack.pushPose();
        poseStack.mulPose(toBone);
        RenderUtil.rotateMatrixAroundBone(poseStack, bone);
        poseStack.translate(0.0, this.gripShift, 0.0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(1.0 / 16.0, 0.125, -0.625);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false,
                poseStack, bufferSource, entity.level(), packedLight, packedOverlay, entity.getId());
        poseStack.popPose();
    }
}
