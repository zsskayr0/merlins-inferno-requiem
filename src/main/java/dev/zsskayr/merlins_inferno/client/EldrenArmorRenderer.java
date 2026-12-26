package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.EldrenArmorItem;

/** Player-worn Eldren armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Old Paragon Armor}. */
public class EldrenArmorRenderer extends GeoArmorRenderer<EldrenArmorItem> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/eldren_armour.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/eldren_armour.png");

    public EldrenArmorRenderer() {
        super(new GeoModel<EldrenArmorItem>() {
            @Override
            public ResourceLocation getModelResource(EldrenArmorItem item) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(EldrenArmorItem item) {
                return TEXTURE;
            }

            @Override
            public ResourceLocation getAnimationResource(EldrenArmorItem item) {
                return null;
            }
        });
    }
}
