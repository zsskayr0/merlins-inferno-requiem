package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.circe.CirceEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Circe: {@code geo/circe.geo.json}, {@code animations/circe.animation.json} and {@code textures/entity/circe/circe.png}. */
public class CirceRenderer extends GeoEntityRenderer<CirceEntity> {
    /** The model is 2.7 blocks tall; this makes a tall woman of it. */
    private static final float SCALE = .65F;

    public CirceRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        withScale(SCALE);
        this.shadowRadius = .4F;
    }

    /** She folds up by herself. */
    @Override protected float getDeathMaxRotation(CirceEntity circe) { return 0; }

    private static final class Model extends GeoModel<CirceEntity> {
        private static final ResourceLocation GEO = id("geo/circe.geo.json"), TEXTURE = id("textures/entity/circe/circe.png"), CLIPS = id("animations/circe.animation.json");

        private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path); }

        @Override public ResourceLocation getModelResource(CirceEntity circe) { return GEO; }
        @Override public ResourceLocation getTextureResource(CirceEntity circe) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(CirceEntity circe) { return CLIPS; }

        /** Her eyes follow whoever she watches, on top of the clip, except while a clip tells her where to look. */
        @Override
        public void setCustomAnimations(CirceEntity circe, long instance, AnimationState<CirceEntity> state) {
            GeoBone head = getAnimationProcessor().getBone("head");
            EntityModelData looks = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (head == null || looks == null || circe.act() != CirceEntity.Act.NONE || circe.isDeadOrDying()) return;
            head.setRotY(head.getRotY() + Mth.clamp(looks.netHeadYaw(), -60, 60) * Mth.DEG_TO_RAD);
            head.setRotX(head.getRotX() + Mth.clamp(looks.headPitch(), -30, 30) * Mth.DEG_TO_RAD);
        }
    }
}
