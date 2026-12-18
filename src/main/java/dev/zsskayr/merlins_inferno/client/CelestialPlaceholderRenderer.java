package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;

/**
 * Temporary look for Gevri'el and Mîkha'el: the vanilla zombie's model and texture, scaled per boss. Each boss registers its
 * own instance, so either can be swapped for its GeckoLib renderer alone once the definitive model exists.
 */
public class CelestialPlaceholderRenderer<T extends CelestialBossEntity> extends HumanoidMobRenderer<T, CelestialPlaceholderRenderer.Model<T>> {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");

    private final float scale;

    public CelestialPlaceholderRenderer(EntityRendererProvider.Context context, float scale) {
        super(context, new Model<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F * scale);
        this.scale = scale;
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(this.scale, this.scale, this.scale);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return ZOMBIE;
    }

    /** The zombie's body with its reaching arms. */
    public static class Model<T extends CelestialBossEntity> extends HumanoidModel<T> {
        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            AnimationUtils.animateZombieArms(this.leftArm, this.rightArm, entity.isAggressive(), this.attackTime, ageInTicks);
        }
    }
}
