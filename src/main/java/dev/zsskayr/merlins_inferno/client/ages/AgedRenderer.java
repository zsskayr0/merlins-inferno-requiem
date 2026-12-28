package dev.zsskayr.merlins_inferno.client.ages;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws an animal with the body and the skin of its age. The layers over it are drawn as they always were, on that body. */
public class AgedRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T> {
    private final AgedModel<T> aged;
    /** While its own skin is drawn, which has a place for every face; the rest is laid out as the adult's texture. */
    private Aged skin;
    private Map<GeoCube, Aged.Eye> eyes = Map.of();
    private float right, left;

    public AgedRenderer(EntityRendererProvider.Context context, AgedModel<T> model) {
        super(context, model);
        aged = model;
    }

    /** The body it has, or null for the model's own. */
    public final Aged aged(T animal) { return aged.aged(animal); }
    /** How far its right eye or its left one is shut, for one whose eyes are part of its head: 0 to 1. */
    protected float shut(T animal, float partial, boolean right) { return 0; }

    @Override public void actuallyRender(PoseStack pose, T animal, BakedGeoModel model, @Nullable RenderType type, MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                                         boolean again, float partial, int light, int overlay, int colour) {
        Aged body = aged.aged(animal);
        right = shut(animal, partial, true);
        left = shut(animal, partial, false);
        eyes = right > 0 || left > 0 ? aged.eyes(animal) : Map.of();
        if (!again) skin = body != null && body.painted() ? body : null;
        super.actuallyRender(pose, animal, model, type, buffers, buffer, again, partial, light, overlay, colour);
        if (!again) skin = null;
    }
    /** Another part of its skin over what is there, from a texture laid out as its coat. */
    public final void over(PoseStack pose, T animal, BakedGeoModel model, ResourceLocation coat, Pigment pigment, MultiBufferSource buffers, float partial, int light, int overlay) {
        Aged body = aged.aged(animal);
        RenderType type = RenderType.entityCutoutNoCull(body == null ? coat : body.skin(coat, pigment));
        skin = body != null && body.painted() ? body : null;
        reRender(model, pose, buffers, animal, type, buffers.getBuffer(type), partial, light, overlay, -1);
        skin = null;
    }

    @Override public void renderCube(PoseStack pose, GeoCube cube, VertexConsumer buffer, int light, int overlay, int colour) {
        Aged.Eye eye = eyes.isEmpty() ? null : eyes.get(cube);
        if (eye != null) {
            pose.translate(0, eye.middle(), 0);
            pose.scale(1, 1 - .97F * (eye.right() ? right : left), 1);
            pose.translate(0, -eye.middle(), 0);
        }
        super.renderCube(pose, cube, buffer, light, overlay, colour);
    }
    @Override public void createVerticesOfQuad(GeoQuad quad, Matrix4f pose, Vector3f normal, VertexConsumer buffer, int light, int overlay, int colour) {
        super.createVerticesOfQuad(skin == null ? quad : skin.skin(quad), pose, normal, buffer, light, overlay, colour);
    }
}
