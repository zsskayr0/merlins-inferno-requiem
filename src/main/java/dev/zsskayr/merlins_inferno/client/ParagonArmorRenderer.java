package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.ParagonArmorItem;

/** Player-worn Paragon armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Paragon Armor}. */
public class ParagonArmorRenderer extends GeoArmorRenderer<ParagonArmorItem> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/paragon_armour.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/paragon_armour.png");

    public ParagonArmorRenderer() {
        super(new GeoModel<ParagonArmorItem>() {
            @Override
            public ResourceLocation getModelResource(ParagonArmorItem item) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(ParagonArmorItem item) {
                return TEXTURE;
            }

            @Override
            public ResourceLocation getAnimationResource(ParagonArmorItem item) {
                return null;
            }
        });
    }
}
