package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** Which face a Hyde or a Krandal has on Xaero's radar: that of its coat, or of its hide's colour. */
public final class CoatFace {
    private CoatFace() {}

    /** Named in assets/xaerominimap/entity/icon/definition/merlins_inferno/hyde.json and krandal.json. */
    public static Object variant(ResourceLocation texture, EntityRenderer<?> renderer, Entity entity) {
        return entity instanceof HydeEntity hyde ? hyde.phenotype().id() : entity instanceof KrandalEntity krandal ? krandal.coat().cloth() : texture;
    }
}
