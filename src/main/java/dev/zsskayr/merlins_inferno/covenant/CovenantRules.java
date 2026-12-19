package dev.zsskayr.merlins_inferno.covenant;

/**
 * The Covenant's rules with nothing of the game in them, so they can be tested alone. Tiers are named after the Circle of the
 * stone that grants them: II (the Overworld shrine) and III (the shrines in the routes' own dimensions). There is no tier I.
 */
public final class CovenantRules {
    public static final int NONE = 0, TIER_II = 2, TIER_III = 3;
    public static final float STRENGTH_II = 0.20F, STRENGTH_III = 0.30F;

    public enum Verdict {
        /** Not sworn: the stone grants its tier. */
        SWEAR,
        /** Sworn to this stone's route at a lower tier: the stone deepens the oath. */
        REAPPLY,
        /** Sworn to this route at this tier or higher. */
        ALREADY,
        /** Sworn to another route. */
        BOUND,
        /** The world has not reached this stone's Circle. */
        DORMANT,
        /** A Third Circle stone outside its route's own dimension. */
        WRONG_PLACE;

        public boolean grants() { return this == SWEAR || this == REAPPLY; }
    }

    /** What touching a stone does: the verdict, and the tier the oath would have after it. */
    public record Result(Verdict verdict, int tier) {}

    private CovenantRules() {
    }

    /**
     * @param sworn       the player has a Covenant
     * @param sameRoute   that Covenant is this stone's route
     * @param tier        the player's stored tier (ignored when not sworn)
     * @param stoneCircle the Circle of the stone's shrine (2 or 3)
     * @param worldCircle the world's Circle
     * @param rightPlace  the stone stands where its Circle belongs (Third Circle stones: their route's dimension)
     */
    public static Result evaluate(boolean sworn, boolean sameRoute, int tier, int stoneCircle, int worldCircle, boolean rightPlace) {
        if (worldCircle < stoneCircle) return new Result(Verdict.DORMANT, tier);
        if (stoneCircle >= TIER_III && !rightPlace) return new Result(Verdict.WRONG_PLACE, tier);
        if (!sworn) return new Result(Verdict.SWEAR, stoneCircle);
        if (!sameRoute) return new Result(Verdict.BOUND, tier);
        if (stoneCircle > tier) return new Result(Verdict.REAPPLY, stoneCircle);
        return new Result(Verdict.ALREADY, tier);
    }

    /** The stored tier as it reads: an oath with no tier (sworn before tiers existed) is tier II. */
    public static int storedTier(boolean sworn, int raw) {
        if (!sworn) return NONE;
        return raw < TIER_II ? TIER_II : Math.min(raw, TIER_III);
    }

    /** The tier in effect: the stored one, held down to the world's Circle (a lowered Circle lowers it, below II it is none). */
    public static int effectiveTier(int tier, int worldCircle) {
        int t = Math.min(tier, worldCircle);
        return t < TIER_II ? NONE : t;
    }

    /** Share of damage the oath adds against the other routes and takes off one's own, for an effective tier. */
    public static float strength(int effectiveTier) {
        return effectiveTier >= TIER_III ? STRENGTH_III : effectiveTier == TIER_II ? STRENGTH_II : 0F;
    }
}
