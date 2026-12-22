package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;

/**
 * One line of the profile's attributes: the species' base, the value in play, and how to write a number ("%s blocks/s").
 * The stat, when there is one, is what the traits move; the profile works out their share from it.
 */
public record ProfileReading(String label, CreatureStat stat, double base, double total, String pattern) {
    public ProfileReading(String label, CreatureStat stat, double base, double total) { this(label, stat, base, total, "%s"); }
}
