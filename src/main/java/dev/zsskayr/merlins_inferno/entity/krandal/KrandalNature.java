package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import net.minecraft.util.RandomSource;

/** What a Krandal's nature is made of and what a minute makes of it, apart from the animal itself. */
final class KrandalNature {
    private static final double WITH = 48, APART = 500;

    private KrandalNature() {}

    /** One saved before the scales, or given a personality by hand, gets a temperament that is still called what it was. */
    static Individuality tempered(Individuality one, RandomSource random) {
        if (one.temperament() != null) return one;
        TemperWord was = TemperWord.of(one.personality());
        Individuality next = one.with(Temperament.born(one.personality(), random));
        for (int i = 0; i < 60 && next.shown() != was; i++) next = one.with(Temperament.born(one.personality(), random));
        return next;
    }

    /** {@code away}: blocks to its owner, without end in another world; NaN for one that has none, or whose owner is not in the game. */
    static Temperament minute(Temperament its, boolean hungry, double away) {
        Temperament next = its.settled(1);
        if (hungry) next = next.felt(Scale.AGGRESSION, .2).felt(Scale.PLAY, -.2);
        if (away < WITH) next = next.felt(Scale.COMPANIONSHIP, .05).felt(Scale.PLAY, .03);
        else if (away > APART) next = next.felt(Scale.COMPANIONSHIP, -.1);
        return next;
    }
}
