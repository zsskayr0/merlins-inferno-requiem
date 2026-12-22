package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.random.RandomGenerator;

/**
 * The rhythm of the offence: how many blows may be chained before the body must stop, and how long it then holds back.
 * This is what guarantees a window after every chain, whatever the dice say.
 */
public final class Pressure {
    private static final int[] MAX_CHAIN = {2, 3, 4};
    private static final int[][] BREATHER = {{30, 45}, {20, 32}, {12, 24}};

    private int chain;
    private long decideAt = Long.MIN_VALUE;

    public static int maxChain(int phase) {
        return MAX_CHAIN[Math.clamp(phase, 1, 3) - 1];
    }

    public static int breather(int phase, RandomGenerator random) {
        int[] range = BREATHER[Math.clamp(phase, 1, 3) - 1];
        return range[0] + random.nextInt(range[1] - range[0] + 1);
    }

    public static int minBreather(int phase) {
        return BREATHER[Math.clamp(phase, 1, 3) - 1][0];
    }

    /** A move chosen from neutral starts a new chain. */
    public void opened() {
        chain = 1;
    }

    /** A link was taken; a structural one is part of the same blow. */
    public void linked(boolean structural) {
        if (!structural) chain++;
    }

    public boolean mayLink(int phase) {
        return chain < maxChain(phase);
    }

    public int chain() {
        return chain;
    }

    /** The chain is over: nothing is chosen before the breather ends. */
    public void rest(long now, int ticks) {
        chain = 0;
        decideAt = Math.max(decideAt, now + ticks);
    }

    /** Takes back part of a breather (a forced answer); never below {@code floor} ticks from now. */
    public void hurry(long now, int floor) {
        decideAt = Math.min(decideAt, now + floor);
    }

    public boolean canDecide(long now) {
        return now >= decideAt;
    }

    public long decideAt() {
        return decideAt;
    }
}
