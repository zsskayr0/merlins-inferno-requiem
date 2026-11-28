package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.LuminiteArmorItem;

/** Player-worn Luminite armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Luminite Armor}, with an animated neon glow layer. */
public class LuminiteArmorRenderer extends GeoArmorRenderer<LuminiteArmorItem> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/luminite_armour.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/luminite_armour.png");

    public LuminiteArmorRenderer() {
        super(new GeoModel<LuminiteArmorItem>() {
            @Override
            public ResourceLocation getModelResource(LuminiteArmorItem item) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(LuminiteArmorItem item) {
                return TEXTURE;
            }

            @Override
            public ResourceLocation getAnimationResource(LuminiteArmorItem item) {
                return null;
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
