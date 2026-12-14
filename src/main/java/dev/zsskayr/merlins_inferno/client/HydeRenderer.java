package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** GeckoLib resolves the eye glowmask from the individual coat texture. */
public final class HydeRenderer extends GeoEntityRenderer<HydeEntity> {
    public HydeRenderer(EntityRendererProvider.Context context) {
        super(context, new HydeModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = .65F;
    }

    /** On a tall wall the whole body pitches up, paws against the blocks. */
    @Override protected void applyRotations(HydeEntity hyde, PoseStack pose, float ageInTicks, float yaw,
                                            float partialTick, float nativeScale) {
        super.applyRotations(hyde, pose, ageInTicks, yaw, partialTick, nativeScale);
        float wall = hyde.wallAmount(partialTick);
        if (wall <= 0) return;
        // Model forward is -Z here: paws end up on the wall face, half a hitbox ahead.
        pose.translate(0, .8F * wall, -hyde.getBbWidth() / 2 * wall);
        pose.mulPose(Axis.XP.rotationDegrees(90 * wall));
    }
}
