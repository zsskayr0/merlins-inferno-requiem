package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.KrandalShieldItem;

/**
 * Draws the Krandal Scute Shield. Its geo is laid out where the vanilla shield's model sits (about the cell's corner,
 * face to +Z), so the item model's display transforms are the vanilla shield's.
 */
public class KrandalShieldRenderer extends GeoItemRenderer<KrandalShieldItem> {
    public KrandalShieldRenderer() {
        super(new GeoModel<>() {
            private static final ResourceLocation MODEL = at("geo/krandal_scute_shield.geo.json");
            private static final ResourceLocation TEXTURE = at("textures/entity/krandal_scute_shield.png");
            private static final ResourceLocation ANIMATION = at("animations/krandal_scute_shield.animation.json");

            @Override public ResourceLocation getModelResource(KrandalShieldItem item) { return MODEL; }
            @Override public ResourceLocation getTextureResource(KrandalShieldItem item) { return TEXTURE; }
            @Override public ResourceLocation getAnimationResource(KrandalShieldItem item) { return ANIMATION; }
        });
    }

    /** In the colours of the scutes it is made of. */
    @Override public ResourceLocation getTextureLocation(KrandalShieldItem item) {
        return getCurrentItemStack() == null ? super.getTextureLocation(item) : ScutePaint.shield(getCurrentItemStack());
    }

    private static ResourceLocation at(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }
}
