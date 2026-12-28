package dev.zsskayr.merlins_inferno.client;

import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.item.EldrenArmorItem;

/** Player-worn Eldren armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Old Paragon Armor}. */
public class EldrenArmorRenderer extends GeoArmorRenderer<EldrenArmorItem> {
    public EldrenArmorRenderer() {
        super(new UpgradedArmorModel<>("eldren"));
        addRenderLayer(new UpgradeGlowLayer<>(this, "eldren", null));
    }
}
