package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Locale;
import java.util.UUID;

/**
 * How a creature reads and answers what is around it. It only steers decisions the creature takes on its own: an order,
 * the reins and the rules of ownership always come first, and friendship never rewrites it. The numbers are shared
 * across species; each species decides where it uses them.
 */
public enum Personality {
    //          alert warn dodges window retreat pursuit recovery calm  roam
    BOLD(       13,   12,  4,     400,   .15F,   1.25,   20,      100,  1.0),
    CALM(        8,   26,  3,     600,   .25F,    .8,    20,       40,   .8),
    AGGRESSIVE( 12,    6,  5,     400,   .20F,   1.5,    16,      100,  1.0),
    CAUTIOUS(   11,   22,  3,     400,   .40F,    .7,    20,      160,   .9),
    CURIOUS(    10,   16,  3,     400,   .25F,   1.0,    20,       80,  1.5);

    /** Blocks at which an intruder is noticed. */
    public final int alertRadius;
    /** Ticks of warning before it acts. */
    public final int warning;
    /** Dodges a taming challenge asks for, and how long the challenge lasts. */
    public final int tamingDodges, tamingWindow;
    /** Below this share of health it gives up a fight it chose. */
    public final float retreatBelow;
    /** How long and how far it keeps after quarry it chose. */
    public final double pursuit;
    /** Ticks between bites it decides on itself. A rider's bites keep the standard rhythm. */
    public final int attackRecovery;
    /** Ticks it keeps away after breaking off. */
    public final int calmDown;
    /** How eagerly it ranges about when left to wander. */
    public final double roam;

    Personality(int alertRadius, int warning, int tamingDodges, int tamingWindow, float retreatBelow, double pursuit,
                int attackRecovery, int calmDown, double roam) {
        this.alertRadius = alertRadius;
        this.warning = warning;
        this.tamingDodges = tamingDodges;
        this.tamingWindow = tamingWindow;
        this.retreatBelow = retreatBelow;
        this.pursuit = pursuit;
        this.attackRecovery = attackRecovery;
        this.calmDown = calmDown;
        this.roam = roam;
    }

    /** Permanent id, saved and synced. */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey() { return "personality.merlins_inferno." + id(); }

    /** Takes on fights it was not ordered into, for a packmate or on its own ground. */
    public boolean volunteers(float healthShare) {
        return switch (this) {
            case CALM -> false;
            case CAUTIOUS -> healthShare >= .5F;
            default -> true;
        };
    }

    /** Goes after foes on its own ground rather than only answering them. */
    public boolean territorial() { return this == BOLD || this == AGGRESSIVE || this == CURIOUS; }

    public static Personality fromId(String id) {
        if (id == null || id.isBlank()) return null;
        String key = id.strip().toLowerCase(Locale.ROOT);
        if (key.equals("wary")) return CAUTIOUS; // the old name
        for (Personality p : values()) if (p.id().equals(key)) return p;
        return null;
    }

    /**
     * The temperament an old save had. One saved with none was never rolled: it took one of the three old tempers from its
     * UUID, so the same three are used here and nothing changes for it.
     */
    public static Personality legacy(String saved, UUID uuid) {
        Personality known = fromId(saved);
        if (known != null) return known;
        Personality[] old = {CALM, BOLD, CAUTIOUS};
        return old[Math.floorMod(uuid.hashCode(), old.length)];
    }

    /** The name older versions of the mod read; the newer personalities have none and fall back there. */
    public String legacyName() { return this == CAUTIOUS ? "WARY" : name(); }
}
