package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The modifiers a set of traits adds up to, and what its genes make of that. Gameplay and the profile both read from here, so what is shown is what is
 * applied. Other sources (armor, roads, friendship) stay where they are and multiply on top, and so do its
 * genes; only traits are added up here, which is what keeps them from stacking with each other past the bounds of {@link CreatureStat}.
 */
public final class StatSheet {
    public static final StatSheet NONE = new StatSheet(List.of(), null);
    private final List<Trait> traits;
    private final Map<CreatureStat, Double> totals = new EnumMap<>(CreatureStat.class);

    /** Null for one that has none. */
    private final Genes genes;

    private StatSheet(List<Trait> traits, Genes genes) {
        this.genes = genes;
        this.traits = List.copyOf(traits);
        for (Trait t : this.traits) t.effects().forEach((stat, v) -> totals.merge(stat, v, Double::sum));
    }

    public static StatSheet of(List<Trait> traits) { return of(traits, null); }
    static StatSheet of(List<Trait> traits, Genes genes) { return traits.isEmpty() && genes == null ? NONE : new StatSheet(traits, genes); }

    /** Percent stats: the factor on the base, that of its traits within the stat's bounds. Flat stats: always 1. */
    public double multiplier(CreatureStat stat) {
        if (stat.flat) return 1;
        return Math.clamp(1 + totals.getOrDefault(stat, 0D), stat.min, stat.max) * (genes == null ? 1 : genes.factor(stat));
    }

    /** Flat stats: the points added, within bounds. Percent stats: always 0. */
    public double flat(CreatureStat stat) {
        if (!stat.flat) return 0;
        return Math.clamp(totals.getOrDefault(stat, 0D), stat.min, stat.max);
    }

    /** The base value with the traits applied. */
    public double apply(CreatureStat stat, double base) { return stat.flat ? base + flat(stat) : base * multiplier(stat); }

    public boolean modifies(CreatureStat stat) { return totals.getOrDefault(stat, 0D) != 0; }

    public record Contribution(Trait trait, double amount) {}

    /** Each trait's share, as written on it, for the profile's breakdown. */
    public List<Contribution> contributions(CreatureStat stat) {
        List<Contribution> list = new ArrayList<>(2);
        for (Trait t : traits) if (t.effect(stat) != 0) list.add(new Contribution(t, t.effect(stat)));
        return list;
    }

    public List<Trait> traits() { return traits; }
}
