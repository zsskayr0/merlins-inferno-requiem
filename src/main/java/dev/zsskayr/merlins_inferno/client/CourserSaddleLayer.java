package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserTuning;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Either saddle and its load, on the place of its back that every body has for them. They are made by the docs' courser/mod/source/saddle.py. */
final class CourserSaddleLayer extends GeoRenderLayer<CourserEntity> {
    private static final ResourceLocation MODEL = CoatPaint.at("geo/courser_saddle.geo.json"), LEATHER = CoatPaint.at("textures/entity/courser/saddle.png");
    /** How wide a male's back is to it, and a female's. */
    private static final float NARROW = .88F, BROAD = 1.06F;

    CourserSaddleLayer(CourserRenderer renderer) { super(renderer); }

    @Override public void renderForBone(PoseStack pose, CourserEntity courser, GeoBone bone, RenderType skin, MultiBufferSource buffers, VertexConsumer buffer, float partial, int light, int overlay) {
        if (!bone.getName().equals("saddle_anchor") || courser.isInvisible() || !courser.hasSaddle() && !courser.packed()) return;
        var gear = software.bernie.geckolib.cache.GeckoLibCache.getBakedModels().get(MODEL);
        if (gear == null) return;
        VertexConsumer leather = buffers.getBuffer(RenderType.entityCutoutNoCull(LEATHER));
        boolean great = courser.twoSeats();
        pose.pushPose();
        pose.translate(bone.getPivotX() / 16, bone.getPivotY() / 16, bone.getPivotZ() / 16 + (great ? 0 : CourserTuning.SEAT_BACK / 16));
        pose.scale(courser.female() ? BROAD : NARROW, 1, 1);
        if (courser.hasSaddle()) draw(pose, gear, great ? "great" : "saddle", leather, light, overlay);
        if (courser.packed()) {
            draw(pose, gear, great ? "great_load" : "load", leather, light, overlay);
            if (courser.loadRows() > CourserTuning.ROWS) draw(pose, gear, great ? "great_load_more" : "load_more", leather, light, overlay);
        }
        pose.popPose();
        // what is drawn of the body after this is of its own skin again
        buffers.getBuffer(skin);
    }
    private void draw(PoseStack pose, software.bernie.geckolib.cache.object.BakedGeoModel gear, String part, VertexConsumer leather, int light, int overlay) {
        gear.getBone(part).ifPresent(bone -> getRenderer().renderCubesOfBone(pose, bone, leather, light, overlay, -1));
    }
}
