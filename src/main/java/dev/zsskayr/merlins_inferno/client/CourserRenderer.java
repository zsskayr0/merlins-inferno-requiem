package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** The model as approved, with the body of its breed, sex and age, and what it wears. */
public final class CourserRenderer extends GeoEntityRenderer<CourserEntity> {
    public CourserRenderer(EntityRendererProvider.Context context) {
        super(context, new CourserModel());
        addRenderLayer(new CourserSaddleLayer(this));
        shadowRadius = .8F;
    }

    /** A shadow as wide as the body. */
    @Override protected float getShadowRadius(CourserEntity courser) { return super.getShadowRadius(courser) * courser.getScale(); }
    /** It goes down by its own death clip: nothing tips it over, and it does not stay red for all of it. */
    @Override protected float getDeathMaxRotation(CourserEntity courser) { return 0; }
    @Override public int getPackedOverlay(CourserEntity courser, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(courser.hurtTime > 0 || courser.deathTime > 0 && courser.deathTime < 10));
    }
}
