package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** GeckoLib resolves the eye glowmask from the first coat that each is painted on: all have the same eyes. */
public final class HydeRenderer extends GeoEntityRenderer<HydeEntity> {
    public HydeRenderer(EntityRendererProvider.Context context) {
        super(context, new HydeModel());
        // Order matters: coat, its glow, then worn gear. A saddle layer belongs before the armor.
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override protected ResourceLocation getTextureResource(HydeEntity hyde) { return HydePaint.drawing(hyde.coat()); }
            @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                         MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                         int light, int overlay) {
                if (!hyde.motion().eyesShut()) super.render(pose, hyde, model, type, buffers, buffer, partialTick, light, overlay);
            }
        });
        addRenderLayer(new Eyelids(this));
        addRenderLayer(new HydeSaddleLayer(this));
        addRenderLayer(new CreatureArmorLayer<>(this));
        addRenderLayer(new ChargeAura(this));
        this.shadowRadius = .65F;
    }

    /** Asleep, dead or blinking: the skin closes over the eyes, which stop glowing (scripts/hyde/life_lids.py). */
    private static final class Eyelids extends GeoRenderLayer<HydeEntity> {
        private Eyelids(GeoRenderer<HydeEntity> renderer) { super(renderer); }

        @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                     MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                     int light, int overlay) {
            if (type == null || hyde.isInvisible() || !hyde.motion().eyesShut()) return;
            RenderType lids = RenderType.entityCutoutNoCull(HydePaint.lids(hyde.coat()));
            getRenderer().reRender(model, pose, buffers, hyde, lids, buffers.getBuffer(lids), partialTick, light, overlay, -1);
        }
    }

    /** It lies down to die by itself (the death clips): nothing tips it over, and it does not stay red for all of it. */
    @Override protected float getDeathMaxRotation(HydeEntity hyde) { return 0; }
    @Override public int getPackedOverlay(HydeEntity hyde, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(hyde.hurtTime > 0 || hyde.deathTime > 0 && hyde.deathTime < 10));
    }

    /** While charging, a red energy shell crawls over the body (the charged creeper's effect, tinted). */
    private static final class ChargeAura extends GeoRenderLayer<HydeEntity> {
        private static final ResourceLocation SWIRL =
                ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");

        private ChargeAura(GeoRenderer<HydeEntity> renderer) { super(renderer); }

        @Override public void render(PoseStack pose, HydeEntity hyde, BakedGeoModel model, RenderType type,
                                     MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                     int light, int overlay) {
            if (hyde.movementState() != HydeMovementState.CHARGE) return;
            float scroll = (hyde.tickCount + partialTick) * .03F % 1;
            RenderType aura = RenderType.energySwirl(SWIRL, scroll, scroll);
            pose.pushPose();
            pose.scale(1.08F, 1.08F, 1.08F);
            getRenderer().reRender(model, pose, buffers, hyde, aura, buffers.getBuffer(aura), partialTick,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, 197, 43, 30));
            pose.popPose();
        }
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
