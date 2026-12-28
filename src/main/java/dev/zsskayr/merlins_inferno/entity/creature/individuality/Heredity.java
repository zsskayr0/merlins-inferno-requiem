package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.RandomSource;

/** Who the young of two is: something of either, and something nobody saw coming. */
public final class Heredity {
    /** How often a trait of a parent's is handed on, and how much of what lies between its parents a scale may stray from. */
    static final double TRAIT = .35, STRAYS = 20;
    private Heredity() {}

    /** A parent: what it is, and which it is, for one from before there were genes. */
    public record Parent(Individuality is, UUID id) {
        Genes genes() { return is.genes() != null ? is.genes() : Genes.settled(id); }
    }

    public static Individuality young(Parent mother, Parent father, String species, IndividualityWeights weights, RandomSource random) {
        List<Trait> traits = traits(mother.is.traits(), father.is.traits(), species, weights, random);
        Genes genes = Genes.young(mother.genes(), father.genes(), random);
        Temperament a = mother.is.temperament(), b = father.is.temperament();
        if (a == null || b == null) return new Individuality((random.nextBoolean() ? mother : father).is.personality(), traits).with(genes);
        int[] birth = new int[Temperament.Scale.values().length];
        for (var scale : Temperament.Scale.values()) {
            double share = .25 + .5 * random.nextDouble(), stray = (random.nextDouble() + random.nextDouble() - 1) * STRAYS;
            birth[scale.ordinal()] = (int) Math.round(Math.clamp(a.birth(scale) * share + b.birth(scale) * (1 - share) + stray, 0, 100));
        }
        Temperament nature = Temperament.chosen(birth[0], birth[1], birth[2], birth[3], birth[4]);
        return new Individuality(nature.nearest(), traits, nature).with(genes);
    }
    /** Now and then one from its parents; for want of any, one of its own, as in the wild. */
    private static List<Trait> traits(List<Trait> mother, List<Trait> father, String species, IndividualityWeights weights, RandomSource random) {
        List<Trait> theirs = new ArrayList<>(mother), held = new ArrayList<>(CreatureTraits.MAX);
        theirs.addAll(father);
        for (int i = theirs.size(); i > 1; i--) java.util.Collections.swap(theirs, i - 1, random.nextInt(i));
        for (Trait one : theirs)
            if (held.size() < CreatureTraits.MAX && random.nextDouble() < TRAIT && !held.contains(one) && CreatureTraits.compatible(held, one, species)) held.add(one);
        Trait own = held.isEmpty() ? weights.pick(held, species, false, random) : null;
        if (own != null) held.add(own);
        if (held.size() == 1 && random.nextFloat() < weights.secondTraitChance() / 2) {
            Trait second = weights.pick(held, species, random.nextFloat() < weights.flawChance(), random);
            if (second != null) held.add(second);
        }
        return held;
    }
}
