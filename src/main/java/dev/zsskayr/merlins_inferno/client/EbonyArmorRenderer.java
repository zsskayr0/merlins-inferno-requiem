package dev.zsskayr.merlins_inferno.client;

import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.item.EbonyArmorItem;

/** Player-worn Ebony armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Ebony Armor}. */
public class EbonyArmorRenderer extends GeoArmorRenderer<EbonyArmorItem> {
    public EbonyArmorRenderer() {
        super(new UpgradedArmorModel<>("ebony"));
        addRenderLayer(new UpgradeGlowLayer<>(this, "ebony", null));
    }
}
