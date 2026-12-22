package dev.zsskayr.merlins_inferno.client.mikhael;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;

import software.bernie.geckolib.renderer.GeoEntityRenderer;

import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;

/**
 * Draws Mikha'el's own model. The marks his blows leave on the ground are not his body's and stay with the combat
 * engine's telegraph renderer.
 */
public class MikhaelRenderer extends GeoEntityRenderer<MikhaelEntity> {
    public MikhaelRenderer(EntityRendererProvider.Context context) {
        super(context, new MikhaelModel());
        // Renderers are built again on every resource reload, and so is the rig they pose from.
        MikhaelRig.load(context.getResourceManager());
        this.shadowRadius = 1.3f;
    }

    /** He falls by his own clip, not by being tipped over. */
    @Override
    protected float getDeathMaxRotation(MikhaelEntity entity) {
        return 0;
    }

    /** Red for the instant of a wound, not for the five seconds he takes to fall. */
    @Override
    public int getPackedOverlay(MikhaelEntity entity, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(entity.hurtTime > 0 && !entity.isDeadOrDying()));
    }
}
