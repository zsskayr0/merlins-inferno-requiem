package dev.zsskayr.merlins_inferno.client;

import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.AndrasEntity;

/** Client-only light mask and short ember trail along the animated cutting edge. */
final class AndrasGlowLayer extends GeoRenderLayer<AndrasEntity> {
    private static final ResourceLocation MASK = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "textures/entity/andras/andras_glow.png");
    private static final String[] EDGE = {"ember_heel", "ember_edge", "ember_tip"};
    private static final DustParticleOptions FIRE = new DustParticleOptions(new Vector3f(241, 123, 67).div(255), 0.85F);
    private static final DustParticleOptions COAL = new DustParticleOptions(new Vector3f(216, 34, 54).div(255), 0.6F);
    private final Map<AndrasEntity, Integer> lastEmission = new WeakHashMap<>();

    AndrasGlowLayer(GeoRenderer<AndrasEntity> renderer) {
        super(renderer);
    }

    @Override
    public void preRender(PoseStack pose, AndrasEntity boss, BakedGeoModel model, @Nullable RenderType type,
                          @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer, float partialTick,
                          int light, int overlay) {
        for (String name : EDGE) model.getBone(name).ifPresent(bone -> bone.setTrackingMatrices(true));
    }

    @Override
    public void render(PoseStack pose, AndrasEntity boss, BakedGeoModel model, @Nullable RenderType type,
                       MultiBufferSource buffers, @Nullable VertexConsumer buffer, float partialTick, int light, int overlay) {
        if (boss.isInvisible()) return;

        // The slash clip raises an empty marker only during its outgoing arc.
        if (boss.isAlive() && model.getBone("trail").filter(b -> b.getPosY() > 0.5F).isPresent()
                && lastEmission.getOrDefault(boss, -1) != boss.tickCount) {
            lastEmission.put(boss, boss.tickCount);
            for (String name : EDGE) model.getBone(name).ifPresent(bone -> {
                var p = bone.getWorldPosition();
                boss.level().addParticle(FIRE, p.x, p.y, p.z, 0, 0.025, 0);
                boss.level().addParticle(COAL, p.x, p.y, p.z, 0, 0.055, 0);
            });
        }

        RenderType glow = RenderType.entityTranslucentEmissive(MASK);
        getRenderer().reRender(model, pose, buffers, boss, glow, buffers.getBuffer(glow), partialTick,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
    }
}
