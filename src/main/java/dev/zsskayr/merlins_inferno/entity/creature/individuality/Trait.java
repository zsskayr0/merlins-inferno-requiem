package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Map;
import java.util.Set;

/**
 * A physical aptitude. The id is permanent: it is what saves, syncs and, later, is inherited, so a trait is renamed only
 * in its translation. Effects are fractions for percent stats (.05 = +5%) and points for flat ones.
 *
 * @param species  the species that can have it; empty means every species
 * @param specialty a single word for what it is good at, also a translation key
 */
public record Trait(String id, boolean negative, String specialty, Set<String> species, Map<CreatureStat, Double> effects) {
    public Trait {
        species = Set.copyOf(species);
        effects = java.util.Collections.unmodifiableMap(new java.util.EnumMap<>(effects));
    }

    public boolean fits(String forSpecies) { return species.isEmpty() || species.contains(forSpecies); }

    public double effect(CreatureStat stat) { return effects.getOrDefault(stat, 0D); }

    public String translationKey() { return "trait.merlins_inferno." + id; }
}
