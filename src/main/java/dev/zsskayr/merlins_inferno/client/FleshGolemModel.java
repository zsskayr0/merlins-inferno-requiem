package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.FleshGolemEntity;

/**
 * The Flesh Golem's Blockbench geometry, animations and texture, plus two layers added on top of whatever clip plays:
 * the neck and head turn toward where it looks, and a hit rocks the mass back (chest, head, jaw, arms) and lets it
 * swing forward again, damped, instead of a flat flinch.
 */
public class FleshGolemModel extends GeoModel<FleshGolemEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/flesh_golem.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
            "textures/entity/flesh_golem/flesh_golem.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
            "animations/flesh_golem.animation.json");

    @Override
    public ResourceLocation getModelResource(FleshGolemEntity golem) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FleshGolemEntity golem) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FleshGolemEntity golem) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(FleshGolemEntity golem, long instanceId, AnimationState<FleshGolemEntity> state) {
        if (golem.isDeadOrDying()) {
            return;
        }
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data != null) {
            float yaw = Mth.clamp(data.netHeadYaw(), -70F, 70F) * Mth.DEG_TO_RAD;
            float pitch = Mth.clamp(data.headPitch(), -30F, 30F) * Mth.DEG_TO_RAD;
            turn("Neck", pitch * .3F, yaw * .4F, 0);
            turn("Head", pitch * .7F, yaw * .6F, 0);
        }
        if (golem.hurtTime > 0) {
            // ticks since the hit; a heavy body is pushed back late and sways back past where it stood
            float t = golem.hurtDuration - golem.hurtTime + state.getPartialTick();
            float back = recoil(t, 2.2F) - .35F * recoil(t - 4F, 2.5F);
            float head = recoil(t - .8F, 2.0F) - .4F * recoil(t - 4.5F, 2.2F);
            turn("Body2", 7F * back * Mth.DEG_TO_RAD, 0, 0);
            turn("Head", 10F * head * Mth.DEG_TO_RAD, 0, 0);
            turn("face_jaw", -8F * head * Mth.DEG_TO_RAD, 0, 0);
            for (String arm : new String[]{"Arm", "Arm5"}) {
                turn(arm, 5F * head * Mth.DEG_TO_RAD, 0, 6F * back * Mth.DEG_TO_RAD);
            }
            for (String arm : new String[]{"Arm3", "Arm7"}) {
                turn(arm, 5F * head * Mth.DEG_TO_RAD, 0, -6F * back * Mth.DEG_TO_RAD);
            }
        }
    }

    /** 0 before the hit, 1 at peak (ticks), then dying away. */
    private static float recoil(float t, float peak) {
        if (t <= 0) {
            return 0;
        }
        float u = t / peak;
        return u * (float) Math.exp(1 - u);
    }

    /** Adds rotation in GeckoLib's bone space (x is a backward pitch for the torso, as the hit throws it). */
    private void turn(String name, float x, float y, float z) {
        GeoBone bone = getAnimationProcessor().getBone(name);
        if (bone != null) {
            bone.setRotX(bone.getRotX() + x);
            bone.setRotY(bone.getRotY() + y);
            bone.setRotZ(bone.getRotZ() + z);
        }
    }
}
