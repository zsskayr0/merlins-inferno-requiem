package dev.zsskayr.merlins_inferno.celestial;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every balance number of the Sin Counter and the celestial pursuit, read from the COMMON config ({@code Config}) into one
 * immutable value, so the rules ({@link CelestialPursuit}) hold no constants of their own and the tests can hand in theirs.
 * All defaults are provisional (handoff RC-C2: weights, threshold and the curve's ceiling are still TBD).
 *
 * @param sinThreshold          world sins at which the pursuit wakes, for good
 * @param sinWeights            sins per kill, by entity id; entities in {@code merlins_inferno:sinful_kills} not listed here
 *                              weigh {@code defaultSinWeight}
 * @param defaultSinWeight      weight of a tagged entity that has no entry of its own
 * @param chanceCurve           daily chance of the current angel after 0, 1, 2... days without one
 * @param stepAfterCurve        what each further quiet day adds once the curve has run out
 * @param maxChance             the daily chance never climbs above this
 * @param manifestDistance      how far from the player an angel descends, in blocks
 * @param manifestJitter        the distance may vary by up to this many blocks either way
 * @param calmTicks             a pending manifestation the player did not sleep through comes after this many ticks of calm
 * @param arrivalGraceTicks     a player must have been in the world (since login or respawn) this long to be targeted
 * @param leashDistance         a hunter whose prey gets farther than this ascends (the manifestation is interrupted)
 * @param maxManifestationTicks a manifestation that lasts longer than this is interrupted: the angel ascends
 * @param retryCooldownTicks    an interrupted manifestation is pending again, but may not come back before this many ticks
 * @param excludedDimensions    dimension ids where no angel ever descends
 */
public record PursuitSettings(int sinThreshold, Map<String, Integer> sinWeights, int defaultSinWeight, List<Double> chanceCurve,
        double stepAfterCurve, double maxChance, int manifestDistance, int manifestJitter, int calmTicks, int arrivalGraceTicks,
        int leashDistance, int maxManifestationTicks, int retryCooldownTicks, Set<String> excludedDimensions) {

    public static final List<Double> DEFAULT_CURVE = List.of(0.03, 0.05, 0.10, 0.13, 0.17, 0.20);
    public static final List<String> DEFAULT_WEIGHTS = List.of(
            "merlins_inferno:sacred_cultist=1", "merlins_inferno:sacred_priest=3", "merlins_inferno:templar=2");

    public static final PursuitSettings DEFAULTS = new PursuitSettings(20, parseWeights(DEFAULT_WEIGHTS), 1, DEFAULT_CURVE, 0.03, 1.0,
            25, 3, 1200, 600, 96, 12000, 6000, Set.of());

    public PursuitSettings {
        chanceCurve = chanceCurve == null || chanceCurve.isEmpty() ? DEFAULT_CURVE : List.copyOf(chanceCurve);
        sinWeights = sinWeights == null ? Map.of() : Map.copyOf(sinWeights);
        excludedDimensions = excludedDimensions == null ? Set.of() : Set.copyOf(excludedDimensions);
        sinThreshold = Math.max(1, sinThreshold);
        defaultSinWeight = Math.max(0, defaultSinWeight);
        retryCooldownTicks = Math.max(0, retryCooldownTicks);
    }

    /** Sins one kill of {@code entityId} adds (the entity is already known to be in the sinful_kills tag). */
    public int weightOf(String entityId) {
        return Math.max(0, this.sinWeights.getOrDefault(entityId, this.defaultSinWeight));
    }

    /**
     * The chance of the current angel descending on a day that follows {@code quietDays} days without one: the curve while it
     * lasts, then its last value plus {@link #stepAfterCurve} per extra day, never above {@link #maxChance}. Always in 0-1.
     */
    public double chanceAfter(int quietDays) {
        int days = Math.max(0, quietDays);
        double chance;
        if (days < this.chanceCurve.size()) {
            chance = this.chanceCurve.get(days);
        } else {
            chance = this.chanceCurve.get(this.chanceCurve.size() - 1) + this.stepAfterCurve * (days - this.chanceCurve.size() + 1);
        }
        return clamp01(Math.min(chance, this.maxChance));
    }

    /** {@code "namespace:path=weight"} entries; malformed ones are skipped. */
    public static Map<String, Integer> parseWeights(List<? extends String> entries) {
        java.util.HashMap<String, Integer> weights = new java.util.HashMap<>();
        for (String entry : entries) {
            int eq = entry == null ? -1 : entry.lastIndexOf('=');
            if (eq <= 0) {
                continue;
            }
            try {
                weights.put(entry.substring(0, eq).trim(), Math.max(0, Integer.parseInt(entry.substring(eq + 1).trim())));
            } catch (NumberFormatException ignored) {
                // a typo in the config: that entry falls back to the default weight
            }
        }
        return weights;
    }

    static double clamp01(double value) {
        return Double.isNaN(value) ? 0.0 : Math.max(0.0, Math.min(1.0, value));
    }
}
