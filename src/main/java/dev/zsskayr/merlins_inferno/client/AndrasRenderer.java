package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import dev.zsskayr.merlins_inferno.entity.AndrasEntity;

/** Renders {@link AndrasEntity} with {@link AndrasModel}. */
public class AndrasRenderer extends GeoEntityRenderer<AndrasEntity> {
    public AndrasRenderer(EntityRendererProvider.Context context) {
        super(context, new AndrasModel());
        // Both the body and axe use world scale (16 model units per block).
        this.shadowRadius = 0.6F;
        this.addRenderLayer(new AndrasGlowLayer(this));
    }

    /** The death clip already collapses the body; GeckoLib's default extra 90-degree tip-over would stack on it. */
    @Override
    protected float getDeathMaxRotation(AndrasEntity animatable) {
        return 0.0F;
    }
}
