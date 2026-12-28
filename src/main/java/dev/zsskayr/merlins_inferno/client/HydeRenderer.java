package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** GeckoLib resolves the eye glowmask from the first coat that each is painted on, or from an albino's eyes. */
public final class HydeRenderer extends dev.zsskayr.merlins_inferno.client.ages.AgedRenderer<HydeEntity> {
    public HydeRenderer(EntityRendererProvider.Context context) {
        super(context, new HydeModel());
        // Order matters: coat, its glow, then worn gear. A saddle layer belongs before the armor.
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override protected ResourceLocation getTextureResource(HydeEntity hyde) { return HydePaint.eyes(hyde.coat()); }
            @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                         MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                         int light, int overlay) {
                if (hyde.motion().eyesShut()) return;
                darkens = false; // they burn on in the dark of a charge
                super.render(pose, hyde, model, type, buffers, buffer, partialTick, light, overlay);
                darkens = true;
            }
        });
        addRenderLayer(new Eyelids(this));
        addRenderLayer(new HydeSaddleLayer(this));
        addRenderLayer(new CreatureArmorLayer<>(this));
        addRenderLayer(new Charge(this));
        this.shadowRadius = .65F;
    }

    /** Asleep, dead or blinking: the skin closes over the eyes, which stop glowing (scripts/hyde/life_lids.py). */
    private static final class Eyelids extends GeoRenderLayer<HydeEntity> {
        private final HydeRenderer hydes;
        private Eyelids(HydeRenderer renderer) {
            super(renderer);
            hydes = renderer;
        }

        @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                     MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                     int light, int overlay) {
            if (type == null || hyde.isInvisible() || !hyde.motion().eyesShut()) return;
            hydes.over(pose, hyde, model, HydePaint.lids(hyde.coat()), hyde.coat().pigment(), buffers, partialTick, light, overlay);
        }
    }

    /** It lies down to die by itself (the death clips): nothing tips it over, and it does not stay red for all of it. */
    @Override protected float getDeathMaxRotation(HydeEntity hyde) { return 0; }
    /** Nor does it flash twice a second while its fire feeds on its blood. */
    @Override public int getPackedOverlay(HydeEntity hyde, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(hyde.hurtTime > 0 && !hyde.bleeding() || hyde.deathTime > 0 && hyde.deathTime < 10));
    }

    /** Over all of it, what a charge makes of its shape. */
    private static final class Charge extends GeoRenderLayer<HydeEntity> {
        private final HydeRenderer hydes;
        private Charge(HydeRenderer renderer) {
            super(renderer);
            hydes = renderer;
        }

        @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                     MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                     int light, int overlay) {
            if (hydes.charge != null) hydes.charge.draw(pose, hyde, buffers, partialTick, light);
            if (hydes.stride != null) hydes.stride.frame(hyde, partialTick);
        }
    }

    /** The charge of the one being drawn, and its shape while that is to be had: not from a page, nor from a shader pack's sun. */
    private HydeCharge charge;
    private HydeSilhouette shape;
    /** What its paws do to the world, likewise; and the one of them that is being drawn, or -1. */
    private HydeStride stride;
    private int paw = -1;
    private BakedGeoModel body;
    /** Whether what is drawn now is a part of its shape, is its own skin, is of its head, goes dark with it, and is a flat piece of fur. */
    private boolean taking, skinning, head, darkens, card;
    private float partial;
    /** How much of it is drawn where this is its shadow, and the faces that are left out. */
    private int much;
    private java.util.Set<GeoQuad> unseen = java.util.Set.of();

    @Override public void render(HydeEntity hyde, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        charge = HydeCharge.of(hyde);
        boolean flat = RenderSystem.getProjectionMatrix().m33() == 1;
        shape = charge == null || flat ? null : charge.begin();
        stride = flat ? null : HydeStride.begin(hyde);
        partial = partialTick;
        // what a charge or its paws do is taken from all of it
        much = charge == null && stride == null ? FarShadow.of(hyde, partialTick) : FarShadow.WHOLE;
        darkens = true;
        try {
            super.render(hyde, yaw, partialTick, pose, buffers, light);
        } finally {
            charge = null;
            shape = null;
            stride = null;
            body = null;
            taking = false;
            unseen = java.util.Set.of();
        }
    }
    @Override public void actuallyRender(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                                         VertexConsumer buffer, boolean again, float partialTick, int light, int overlay, int colour) {
        if (!again) {
            body = model;
            unseen = dev.zsskayr.merlins_inferno.client.ages.MountAges.HYDE.unseen(model, hyde.female(), much);
        }
        skinning = !again;
        // the body once, and what it wears that has a shape of its own
        taking = shape != null && (!again || model != body);
        super.actuallyRender(pose, hyde, model, type, buffers, buffer, again, partialTick, light, overlay, colour);
        taking = skinning = false;
    }
    @Override public void renderCubesOfBone(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
        head = body != null && body.getBone("head").orElse(null) == bone;
        paw = stride != null && skinning ? HydeStride.paw(bone.getName()) : -1;
        super.renderCubesOfBone(pose, bone, buffer, light, overlay, colour);
        head = false;
        paw = -1;
    }
    @Override public void renderCube(PoseStack pose, GeoCube cube, VertexConsumer buffer, int light, int overlay, int colour) {
        card = cube.size().x == 0 || cube.size().y == 0 || cube.size().z == 0;
        super.renderCube(pose, cube, buffer, light, overlay, colour);
    }
    @Override public void createVerticesOfQuad(GeoQuad quad, Matrix4f pose, Vector3f normal, VertexConsumer buffer, int light, int overlay, int colour) {
        if (!unseen.isEmpty() && unseen.contains(quad)) return;
        if (taking) {
            var corners = quad.vertices();
            Vector3f[] at = new Vector3f[4];
            float[] uv = new float[8];
            for (int i = 0; i < 4; i++) {
                at[i] = pose.transformPosition(corners[i].position(), new Vector3f());
                uv[i * 2] = corners[i].texU();
                uv[i * 2 + 1] = corners[i].texV();
            }
            // the library turns the way that a flat piece looks about, by where it stands in the world
            shape.add(at, card ? pose.transformDirection(new Vector3f(quad.normal())) : normal, uv, head, card);
        }
        if (paw >= 0) for (var corner : quad.vertices()) stride.corner(paw, pose.transformPosition(corner.position(), new Vector3f()));
        super.createVerticesOfQuad(quad, pose, normal, buffer, light, overlay, charge != null && darkens ? charge.shade(colour, partial) : colour);
    }

    /** A shadow as wide as the body: a cub's is a quarter of an adult's. */
    @Override protected float getShadowRadius(HydeEntity hyde) { return super.getShadowRadius(hyde) * hyde.getScale(); }

    @Override protected int getBlockLightLevel(HydeEntity hyde, net.minecraft.core.BlockPos pos) {
        return dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera.light(hyde, super.getBlockLightLevel(hyde, pos));
    }

    /** On a tall wall the whole body pitches up, paws against the blocks. */
    @Override protected void applyRotations(HydeEntity hyde, PoseStack pose, float ageInTicks, float yaw,
                                            float partialTick, float nativeScale) {
        super.applyRotations(hyde, pose, ageInTicks, yaw, partialTick, nativeScale);
        float wall = hyde.wallAmount(partialTick);
        if (wall <= 0) return;
        // Model forward is -Z here: paws end up on the wall face, half a hitbox ahead. The pose is already scaled to
        // the body, the hitbox is not.
        pose.translate(0, .8F * wall, -hyde.getBbWidth() / 2 / nativeScale * wall);
        pose.mulPose(Axis.XP.rotationDegrees(90 * wall));
    }
}
