package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * The Aegis (Psalm 91:4, Ephesians 6:16): the Fervor turned into a shield. A single blow heavier than
 * {@link ProphetSettings#aegisThreshold} of the bearer's max health, with Fervor to pay, is cut by
 * {@link ProphetSettings#aegisReduction}. Free of the game so it can be tested; {@link ProphetHandler} raises it.
 * <p>
 * It is never a death save - refusing death is the Mark of the Damned's: a blow that still kills after the cut, kills. The Silence
 * of El takes it away, and {@link ProphetSettings#aegisIcdTicks} keeps blows landing together from draining the Fervor at once.
 */
public final class Aegis {
    private Aegis() {
    }

    /** Whether the Aegis takes this blow (its damage after armor and the like). */
    public static boolean shields(float damage, float maxHealth, int fervor, boolean silenced, long now, long readyAt, ProphetSettings s) {
        return !silenced && fervor >= s.aegisCost() && now >= readyAt && maxHealth > 0.0F && Float.isFinite(damage)
                && damage > s.aegisThreshold() * maxHealth;
    }

    /** What is left of the blow once the Aegis took its share. */
    public static float reduce(float damage, ProphetSettings s) {
        return (float) (damage * (1.0 - s.aegisReduction()));
    }
}
