package dev.zsskayr.merlins_inferno.client;

import java.util.Arrays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** The saddle uses the animated torso pose and an independent equipment atlas. */
final class HydeSaddleLayer extends GeoRenderLayer<HydeEntity> {
    private static final ResourceLocation MODEL = asset("geo/hyde_saddle.geo.json");
    private static final ResourceLocation LEATHER = asset("textures/entity/hyde/equipment/saddle.png");
    private static final ResourceLocation GIRTH = asset("textures/entity/hyde/equipment/saddle_girth.png");

    private GeoBone cachedBody;
    private GeoCube girthSurface;

    private final HydeRenderer hydes;

    HydeSaddleLayer(HydeRenderer renderer) {
        super(renderer);
        hydes = renderer;
    }

    @Override
    public void renderForBone(PoseStack pose, HydeEntity hyde, GeoBone bone, RenderType skinType,
                              MultiBufferSource buffers, VertexConsumer skinBuffer, float partialTick,
                              int light, int overlay) {
        if (!bone.getName().equals("body") || bone.isHidden() || !hyde.hasSaddle() || hyde.isInvisible()) return;
        GeoCube leather = HydeSaddleLeather.mesh();
        if (leather == null) return;
        var aged = hydes.aged(hyde);
        if (cachedBody != bone) {
            girthSurface = bone.getCubes().stream().filter(cube -> Mth.equal(cube.pivot().z(), 3.3))
                    .findFirst().map(HydeSaddleLayer::girthFaces).orElse(null);
            cachedBody = bone;
        }
        if (girthSurface != null) {
            pose.pushPose();
            getRenderer().renderCube(pose, girthSurface, buffers.getBuffer(RenderType.armorCutoutNoCull(GIRTH)),
                    light, overlay, -1);
            pose.popPose();
        }
        VertexConsumer saddleBuffer = buffers.getBuffer(RenderType.entityCutoutNoCull(LEATHER));
        pose.pushPose();
        getRenderer().renderCube(pose, aged == null ? leather : aged.worn(leather, "body"), saddleBuffer, light, overlay, -1);
        pose.popPose();
        var frame = getGeoModel().getBakedModel(MODEL);
        (aged == null ? frame : aged.worn(frame)).getBone("body").ifPresent(saddle ->
                getRenderer().renderCubesOfBone(pose, saddle, saddleBuffer, light, overlay, -1));
    }

    private static GeoCube girthFaces(GeoCube waist) {
        // The coat reuses these UVs on the limbs and pelvis. Only the waist receives the girth.
        GeoQuad[] quads = Arrays.stream(waist.quads()).filter(quad -> quad != null && switch (quad.direction()) {
            case EAST, WEST, DOWN -> true;
            default -> false;
        }).map(quad -> new GeoQuad(quad.vertices(), quad.normal(), quad.direction())).toArray(GeoQuad[]::new); // its own, so none takes the place an aged skin has for it
        return new GeoCube(quads, waist.pivot(), waist.rotation(), waist.size(), waist.inflate(), waist.mirror());
    }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }
}
