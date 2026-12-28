package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCloth;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** What a Hyde or a Krandal is drawn as in the interface: its coat, or its hide's colour, or white or black all over. */
public final class CoatFace {
    private CoatFace() {}

    /** Named in assets/xaerominimap/entity/icon/definition/merlins_inferno/hyde.json and krandal.json. */
    public static Object variant(ResourceLocation texture, EntityRenderer<?> renderer, Entity entity) {
        return entity instanceof HydeEntity hyde ? of(hyde) : entity instanceof KrandalEntity krandal ? of(krandal) : texture;
    }
    static String of(HydeEntity hyde) { return or(hyde.coat().pigment(), hyde.phenotype().id()); }
    static String of(KrandalEntity krandal) { return or(krandal.coat().pigment(), krandal.coat().cloth()); }
    private static String or(Pigment pigment, String coat) { return pigment == Pigment.OWN ? coat : WyvernCloth.word(pigment); }
}
