package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import net.minecraft.util.RandomSource;

/** How a Hyde that only had a personality comes by its scales. */
public final class HydeTemper {
    private static final int TRIES = 60;
    private HydeTemper() {}

    /** One saved before the scales, or given a personality by hand, gets a temperament that still goes by the word it had. */
    public static Individuality tempered(Individuality one, RandomSource random) {
        if (one.temperament() != null) return one;
        Individuality next = one.with(Temperament.born(one.personality(), random));
        for (int i = 0; i < TRIES && next.shown() != TemperWord.of(one.personality()); i++) next = one.with(Temperament.born(one.personality(), random));
        return next;
    }
}
