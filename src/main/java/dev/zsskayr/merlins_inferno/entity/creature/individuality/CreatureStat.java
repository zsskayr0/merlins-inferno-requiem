package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Locale;

/**
 * Everything a trait may change, for any species. A species reads the stats its own systems have and ignores the rest.
 * Percent stats add up their contributions and are clamped, so no mix of sources can run away or reach zero: the bounds
 * are the hard limits of the whole system, not a balancing suggestion.
 */
public enum CreatureStat {
    MAX_HEALTH(false, false, .8, 1.25),
    HEALING(false, false, .8, 1.25),
    ARMOR_TOUGHNESS(true, false, -4, 4),
    KNOCKBACK_RESISTANCE(false, false, .8, 1.25),
    ATTACK_DAMAGE(false, false, .85, 1.15),
    MAX_STAMINA(false, false, .8, 1.25),
    STAMINA_RECOVERY(false, false, .75, 1.3),
    SPRINT_SPEED(false, false, .95, 1.06),
    ACCELERATION(false, false, .8, 1.2),
    BRAKING(false, false, .8, 1.2),
    TURN_CONTROL(false, false, .8, 1.2),
    MOMENTUM_RETENTION(false, false, .8, 1.2),
    GRIP(false, false, .8, 1.3),
    JUMP_POWER(false, false, .9, 1.12),
    LOCOMOTION_COST(false, true, .8, 1.2),
    CLIMB_COST(false, true, .8, 1.2),
    /** Never below .8: a charge always costs breath. */
    CHARGE_COST(false, true, .8, 1.2);

    /** Flat stats add points; the others scale a base by {@code 1 + sum}. */
    public final boolean flat;
    /** Lower is better, for colouring a reading. */
    public final boolean cost;
    public final double min, max;

    CreatureStat(boolean flat, boolean cost, double min, double max) {
        this.flat = flat;
        this.cost = cost;
        this.min = min;
        this.max = max;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** Whether a contribution of this sign helps the creature. */
    public boolean favourable(double amount) { return cost ? amount < 0 : amount > 0; }
}
