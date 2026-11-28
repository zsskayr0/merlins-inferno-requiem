package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import dev.zsskayr.merlins_inferno.entity.TemplarEntity;

/** Renders {@link TemplarEntity} with {@link TemplarModel}, plus its Seraphium sword ({@link HeldItemGeoLayer}). */
public class TemplarRenderer extends GeoEntityRenderer<TemplarEntity> {
    public TemplarRenderer(EntityRendererProvider.Context context) {
        super(context, new TemplarModel());
        this.shadowRadius = 0.5F;
        this.addRenderLayer(new HeldItemGeoLayer<>(this, "bipedRightArm", -1.5 / 16.0, this::modelTranslations));
    }

    /** The model-space origin GeckoLib keeps protected; {@link HeldItemGeoLayer} needs it to find the hand. */
    public org.joml.Matrix4f modelTranslations() {
        return this.modelRenderTranslations;
    }
}
