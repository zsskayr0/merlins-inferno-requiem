package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Neutral engineering proxy until the new anatomy passes the user's art approval. */
public final class HydeRenderer extends GeoEntityRenderer<HydeEntity> {
    public HydeRenderer(EntityRendererProvider.Context context) {
        super(context, new HydeModel());
        this.shadowRadius = .65F;
    }
}
