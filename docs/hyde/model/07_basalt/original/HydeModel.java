package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Isolated collision proxy. Rejected creature geometry/pose logic was removed pending art approval. */
public final class HydeModel extends GeoModel<HydeEntity> {
    private static final ResourceLocation MODEL = asset("geo/hyde.geo.json");
    private static final ResourceLocation TEXTURE = asset("textures/entity/hyde/hyde.png");
    private static final ResourceLocation ANIMATION = asset("animations/hyde.animation.json");

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    @Override public ResourceLocation getModelResource(HydeEntity entity) { return MODEL; }
    @Override public ResourceLocation getTextureResource(HydeEntity entity) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(HydeEntity entity) { return ANIMATION; }

}
