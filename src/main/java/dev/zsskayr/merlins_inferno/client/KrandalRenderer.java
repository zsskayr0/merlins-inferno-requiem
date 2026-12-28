package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import dev.zsskayr.merlins_inferno.client.ages.AgedRenderer;

/** The model as approved, with the body of its age: a tadpole at first. */
public final class KrandalRenderer extends AgedRenderer<KrandalEntity> {
    public KrandalRenderer(EntityRendererProvider.Context context) {
        super(context, new KrandalModel());
        shadowRadius = 1.6F;
    }

    /** A shadow as wide as the body. */
    @Override protected float getShadowRadius(KrandalEntity krandal) { return super.getShadowRadius(krandal) * krandal.getScale(); }
    /** A young one blinks, and sleeps with its eyes shut; a grown one shuts them beside another, or only one of them. */
    @Override protected float shut(KrandalEntity krandal, float partial, boolean right) { return krandal.motion().shut(partial, right); }

    /** It goes down by its own death clips: nothing tips it over, and it does not stay red for all of it. */
    @Override protected float getDeathMaxRotation(KrandalEntity krandal) { return 0; }
    @Override public int getPackedOverlay(KrandalEntity krandal, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(krandal.hurtTime > 0 || krandal.deathTime > 0 && krandal.deathTime < 10));
    }
}
