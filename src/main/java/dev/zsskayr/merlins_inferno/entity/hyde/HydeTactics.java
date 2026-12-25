package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;

/**
 * What a Hyde left to itself makes of a foe: the weak it bites, the strong and the many it runs down, passes, and comes back
 * at. And whether there is a way to do it: straight, firm all along and long enough to stop on. Pure Java, no game state.
 */
public final class HydeTactics {
    private HydeTactics() {}

    /** So many foes close together are worth a charge, however weak each of them is. */
    static final int CROWD = 3;
    /** Blocks it wants between them for a charge; how much of that it goes back for; and the most it charges across. */
    static final double NEAR = 6, RUN_UP = 9, FAR = 22;
    /**
     * The sprint a charge of its own is reckoned from, in blocks a tick: with nobody at the reins it keeps to a pace it can
     * stop from within a few blocks, 25.6 blocks a second with the charge on top. The blow is at its hardest well below it.
     */
    static final double PACE = 1.28 / HydeLocomotion.CHARGE_BOOST;
    /** What it sheds of its pace braking, and gains charging, in a tick (see HydeLocomotion). */
    private static final double BRAKES = .13, GAINS = .12;
    /** The tallest step up or down that is still level going, and how far apart the way is looked at. */
    static final double STRIDE = 1.1;
    private static final double EVERY = .75;

    static boolean worth(boolean mighty, int about) { return mighty || about >= CROWD; }

    /**
     * How a personality charges: how many passes before it goes in with its teeth, what share of its breath it will not
     * touch for it, and the ticks it gathers itself between two.
     */
    record Nerve(double passes, double keeps, double rest) {}
    static Nerve nerve(Personality personality) {
        return switch (personality) {
            case AGGRESSIVE -> new Nerve(4, .15, 4);
            case BOLD -> new Nerve(3, .2, 8);
            case CURIOUS -> new Nerve(2, .3, 16);
            case CALM -> new Nerve(2, .35, 24);
            case CAUTIOUS -> new Nerve(1, .5, 36);
        };
    }
    /** One made of scales charges as what it is made of does. */
    static Nerve nerve(Individuality its) {
        return new Nerve(its.mix(p -> nerve(p).passes()), its.mix(p -> nerve(p).keeps()), its.mix(p -> nerve(p).rest()));
    }
    static boolean breath(int reserve, int capacity, int cost, double keeps) { return reserve >= cost + keeps * capacity; }

    /** Its pace after charging so many blocks from a stand, {@code most} at best. */
    static double paceAfter(double blocks, double most) { return Math.min(most, Math.sqrt(2 * GAINS * Math.max(0, blocks)) + GAINS); }
    /** Blocks it takes to stop from a pace. */
    static double halt(double speed, double braking, double traction) {
        double sheds = BRAKES * Math.max(.1, braking * traction);
        return speed * speed / (2 * sheds) + speed / 2;
    }
    /** All the way a charge at something that far off needs: there, through it and to a stand. */
    static double way(double away, double most, double braking, double traction) {
        return away + 1 + halt(paceAfter(away + 2, most), braking, traction);
    }

    /** Whether its body has room so far ahead, standing at that height over the start. */
    @FunctionalInterface interface Room { boolean fits(double ahead, double height); }

    /**
     * How far of {@code far} it can charge: up to the first drop, wall or place it would not fit. The ground has to be there
     * under both its flanks, {@code half} to each side. {@code from} is how high the start is on the ground's own scale.
     */
    static double clear(double far, double half, double from, HydeFooting.Ground ground, Room room) {
        double at = from;
        for (int i = 1; ; i++) {
            double ahead = Math.min(far, i * EVERY), next = ground.at(0, ahead, at, STRIDE);
            if (missing(next, at) || !room.fits(ahead, next) || missing(ground.at(-half, ahead, next, STRIDE), next)
                    || missing(ground.at(half, ahead, next, STRIDE), next)) return (i - 1) * EVERY;
            if (ahead >= far) return far;
            at = next;
        }
    }
    private static boolean missing(double found, double around) { return found <= around - STRIDE + 1e-6; }
}
