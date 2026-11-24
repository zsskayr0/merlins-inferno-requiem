package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.EbonyArmorItem;

/** Player-worn Ebony armour drawn with the 3D model built from {@code src/Models/Refactored Armors/Ebony Armor}. */
public class EbonyArmorRenderer extends GeoArmorRenderer<EbonyArmorItem> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/ebony_armour.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/ebony_armour.png");

    public EbonyArmorRenderer() {
        super(new GeoModel<EbonyArmorItem>() {
            @Override
            public ResourceLocation getModelResource(EbonyArmorItem item) {
                return MODEL;
            }

            @Override
            public ResourceLocation getTextureResource(EbonyArmorItem item) {
                return TEXTURE;
            }

            @Override
            public ResourceLocation getAnimationResource(EbonyArmorItem item) {
                return null;
            }
        });
    }
}
