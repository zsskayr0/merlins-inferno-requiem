package dev.zsskayr.merlins_inferno.client;

import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.item.LuminiteArmorItem;

/** Player-worn Luminite armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Luminite Armor}, with an animated neon glow layer. */
public class LuminiteArmorRenderer extends GeoArmorRenderer<LuminiteArmorItem> {
    public LuminiteArmorRenderer() {
        super(new UpgradedArmorModel<>("luminite"));
        addRenderLayer(new UpgradeGlowLayer<>(this, "luminite", "entity/luminite_armour_glowing"));
    }
}
