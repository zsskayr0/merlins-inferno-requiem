package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import dev.zsskayr.merlins_inferno.entity.SacredCultistEntity;

/** Renders {@link SacredCultistEntity} with {@link CultistModel}, plus its held sword ({@link HeldItemGeoLayer}). */
public class SacredCultistRenderer extends GeoEntityRenderer<SacredCultistEntity> {
    public SacredCultistRenderer(EntityRendererProvider.Context context) {
        super(context, new CultistModel());
        this.shadowRadius = 0.5F;
        // The model is player-sized (32 px); the cultist stands a touch shorter, matching its 1.95-block hitbox.
        this.withScale(0.95F);
        this.addRenderLayer(new HeldItemGeoLayer<>(this, "Forearm_R", 4.0 / 16.0, this::modelTranslations));
    }

    /** The model-space origin GeckoLib keeps protected; {@link HeldItemGeoLayer} needs it to find the hand. */
    public org.joml.Matrix4f modelTranslations() {
        return this.modelRenderTranslations;
    }

    /** The death clip already collapses the body; GeckoLib's default extra tip-over would stack on it. */
    @Override
    protected float getDeathMaxRotation(SacredCultistEntity animatable) {
        return 0.0F;
    }
}
