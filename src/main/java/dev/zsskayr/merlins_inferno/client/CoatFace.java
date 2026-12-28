package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCloth;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** What a Hyde, a Krandal or a Courser is drawn as in the interface: its coat, or its hide's colour, or white or black all over. */
public final class CoatFace {
    private CoatFace() {}

    /** Named in assets/xaerominimap/entity/icon/definition/merlins_inferno/hyde.json, krandal.json and courser.json. */
    public static Object variant(ResourceLocation texture, EntityRenderer<?> renderer, Entity entity) {
        return entity instanceof HydeEntity hyde ? of(hyde) : entity instanceof KrandalEntity krandal ? of(krandal) : entity instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser ? of(courser) : texture;
    }
    static String of(HydeEntity hyde) { return or(hyde.coat().pigment(), hyde.phenotype().id()); }
    static String of(KrandalEntity krandal) { return or(krandal.coat().pigment(), krandal.coat().cloth()); }
    static String of(dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser) { return courser.callCoat().substring(courser.callCoat().indexOf('/') + 1); }
    private static String or(Pigment pigment, String coat) { return pigment == Pigment.OWN ? coat : WyvernCloth.word(pigment); }
}
