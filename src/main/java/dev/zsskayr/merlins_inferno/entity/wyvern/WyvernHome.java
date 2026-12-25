package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;

/**
 * How far a wyvern goes when it is let wander. Within reach of its home it keeps to that; anywhere else its owner is its
 * home, and goes about with it: it comes after them when they get away, turns up near them once it cannot bear it any more,
 * and has lost sight of them when they are gone altogether.
 */
public final class WyvernHome {
    /** The marks on the scale its owner sets, from 0, and the one it has until then. */
    public static final int MARKS = 10, USUAL = 4;
    /** Blocks one mark is worth to an animal that is neither curious nor cautious. */
    private static final int MARK = 40;
    /** Blocks past its reach it may be carried by a round in the air before its home is no longer its own, or past which it misses its owner; and how far off they are gone. */
    static final int STRAY = 96, LONELY = 128, GONE = 2000;

    enum Apart { NEAR, COMES, LONELY, GONE }

    private WyvernHome() {}

    /** Blocks one of this personality goes from its home at a mark of the scale. */
    public static int reach(int mark, Personality its) { return (int) Math.round(MARK * (clamp(mark) + 1) * share(its)); }
    /** The same for one with a nature of its own, in tens of blocks where that is a mix. */
    public static int reach(int mark, Individuality its) {
        return its.temperament() == null ? reach(mark, its.personality()) : (int) Math.max(1, Math.round(MARK * (clamp(mark) + 1) * its.mix(WyvernHome::share) / 10)) * 10;
    }
    private static double share(Personality its) {
        return switch (its) {
            case CURIOUS -> 2.5;
            case BOLD -> 1.5;
            case AGGRESSIVE -> 1.25;
            case CALM -> .75;
            case CAUTIOUS -> .5;
        };
    }
    public static int clamp(int mark) { return Math.clamp(mark, 0, MARKS - 1); }

    /** Blocks past its reach its owner may go, having been within it, before one on guard leaves the house to go with them. */
    private static final int SLACK = 16;
    /** Whether one on guard watches its home, its owner being this far from that. {@code already}: it did until now. */
    public static boolean guards(double away, int reach, boolean already) { return away <= reach + (already ? SLACK : 0); }

    /** Whether its home is where it keeps to. {@code already}: it did until now, and a round that takes it a little too far changes nothing. */
    static boolean keeps(double away, int reach, boolean already) { return away <= reach + (already ? STRAY : 0); }

    /** What it makes of its owner being this far away. {@code lost}: it has lost sight of them before, and only finds them again once they are near enough not to be missed. */
    static Apart apart(double away, int reach, boolean lost) {
        if (away > GONE || lost && away > reach + LONELY) return Apart.GONE;
        return away > reach + LONELY ? Apart.LONELY : away > reach ? Apart.COMES : Apart.NEAR;
    }
}
