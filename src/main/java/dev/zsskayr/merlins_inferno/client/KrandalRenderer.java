package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** The model as approved, at its own size: nothing scaled, tinted or layered over it. */
public final class KrandalRenderer extends GeoEntityRenderer<KrandalEntity> {
    public KrandalRenderer(EntityRendererProvider.Context context) {
        super(context, new KrandalModel());
        shadowRadius = 1.6F;
    }

    /** It goes down by its own death clips: nothing tips it over, and it does not stay red for all of it. */
    @Override protected float getDeathMaxRotation(KrandalEntity krandal) { return 0; }
    @Override public int getPackedOverlay(KrandalEntity krandal, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(krandal.hurtTime > 0 || krandal.deathTime > 0 && krandal.deathTime < 10));
    }
}
