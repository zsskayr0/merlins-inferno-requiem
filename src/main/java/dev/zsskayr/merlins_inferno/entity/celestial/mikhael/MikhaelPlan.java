package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.util.Set;
import java.util.random.RandomGenerator;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;

/**
 * How Mikha'el carries a fight from one stretch to the next. Each move scores the moment it is in; none of them knows
 * that the last four were fists. This does: it keeps him in one of three stances, lets each last for a few chains, and
 * then makes him leave it.
 * <ul>
 *     <li>{@link Stance#PRESS}: he closes and strikes with fists and wings.</li>
 *     <li>{@link Stance#RANGE}: he stands off and conjures; whoever crowds him is answered with light in the face, or
 *     he makes room with his wings.</li>
 *     <li>{@link Stance#SKY}: he fights from the air, out of a sword's reach, and comes back down on his own - on
 *     Heaven's Wrath when he can.</li>
 * </ul>
 * A stance never forbids anything outright except while he is coming down: it only weighs what the director is choosing
 * between, so an opening that begs for a fist still gets one. Nothing here touches the world; the rules ask it what it
 * wishes and carry that out.
 */
public final class MikhaelPlan {
    public enum Stance { PRESS, RANGE, SKY }

    public enum Wish { NOTHING, HOP_BACK, TAKE_OFF, COME_DOWN }

    /** How many chains each stance lasts, by phase. */
    public static final int[] PRESS_CHAINS = {2, 2, 1}, RANGE_CHAINS = {2, 2, 3}, SKY_CHAINS = {2, 3, 3};
    /** How likely he is to take to the air when a stance on the ground runs out. */
    public static final double[] SKY_CHANCE = {.35, .55, .5};
    /** How often a spent flight ends on Heaven's Wrath when it can, instead of a landing. */
    public static final double DIVE_CHANCE = .55;
    /** The ground he owes between two flights: the time a sword has him within reach. */
    public static final int[] GROUND_BETWEEN_FLIGHTS = {320, 220, 240};
    /** No flight lasts longer than this, whatever he still meant to do up there. */
    public static final int MAX_SKY_TICKS = 280;
    /**
     * How long he waits, standing off or in the air, for something worth throwing. Past it the stance is over: he does
     * not stand and stare while his light comes back to him.
     */
    public static final int PATIENCE = 70;
    /** Inside this gap someone is crowding a stance that wants room. */
    public static final double CROWDED = 3.5;

    private static final Set<String> FISTS = Set.of(MikhaelMoves.ONSLAUGHT_1, MikhaelMoves.BREAKER, MikhaelMoves.REPRISAL);
    private static final Set<String> LIGHT = Set.of(MikhaelMoves.VOLLEY, MikhaelMoves.ORBS, MikhaelMoves.BEAM, MikhaelMoves.REBUKE,
            MikhaelMoves.WRATH);

    private Stance stance = Stance.RANGE;
    private int spent, budget = 1;
    private long since = Long.MIN_VALUE, landedAt = Long.MIN_VALUE, actedAt = Long.MIN_VALUE;
    private boolean started, skyOwed, dives;

    public Stance stance() {
        return stance;
    }

    public int spent() {
        return spent;
    }

    public int budget() {
        return budget;
    }

    /** A chain that struck is over: one less before he moves on. */
    public void chainEnded(long now) {
        spent++;
        actedAt = now;
    }

    /** Whether the stance has had its chains, or has waited too long for the next. */
    private boolean over(long now) {
        return spent >= budget || stance != Stance.PRESS && now - actedAt >= PATIENCE;
    }

    /** His next move off the ground is into the air, whatever the dice would have said. */
    public void demandSky() {
        skyOwed = true;
    }

    /** He is in the air and has no ground to come down to: the flight starts over. */
    public void stayUp(int phase, long now) {
        enter(Stance.SKY, phase, now);
    }

    /** A plan already in {@code stance}, for whoever wants to know what that stance makes of a moment. */
    public static MikhaelPlan in(Stance stance, int phase) {
        MikhaelPlan plan = new MikhaelPlan();
        plan.started = true;
        plan.enter(stance, phase, 0);
        return plan;
    }

    /** Whether this flight is one he means to end by falling on his target. */
    public boolean dives() {
        return stance == Stance.SKY && dives;
    }

    /** Whether he is in the air with nothing left to do there. */
    public boolean descending(long now) {
        return stance == Stance.SKY && (over(now) || now - since >= MAX_SKY_TICKS);
    }

    private void enter(Stance next, int phase, long now) {
        int[] chains = next == Stance.PRESS ? PRESS_CHAINS : next == Stance.RANGE ? RANGE_CHAINS : SKY_CHAINS;
        stance = next;
        spent = 0;
        budget = chains[Math.clamp(phase, 1, 3) - 1];
        since = actedAt = now;
    }

    /**
     * Reads the moment between two chains and says what, if anything, he wants besides a blow.
     *
     * @param canFly whether there is room over him to take off into
     */
    public Wish update(Situation s, long now, boolean canFly, RandomGenerator random) {
        int phase = Math.clamp(s.phase(), 1, 3);
        if (!started) {
            started = true;
            // He opens with light if he is given the room for it.
            enter(s.airborne() ? Stance.SKY : s.gap() <= 5 ? Stance.PRESS : Stance.RANGE, phase, now);
        }
        // The body has the last word on where he is: a blow may have carried him up or brought him down.
        if (s.airborne() && stance != Stance.SKY) {
            skyOwed = false;
            dives = random.nextDouble() < DIVE_CHANCE;
            enter(Stance.SKY, phase, now);
        } else if (!s.airborne() && stance == Stance.SKY) {
            landedAt = now;
            enter(Stance.PRESS, phase, now);
        }
        if (stance == Stance.SKY) return descending(now) ? Wish.COME_DOWN : Wish.NOTHING;
        if (skyOwed) {
            if (canFly) return Wish.TAKE_OFF;
            skyOwed = false;
        }
        if (!over(now)) {
            return stance == Stance.RANGE && s.gap() <= CROWDED && s.backFree() ? Wish.HOP_BACK : Wish.NOTHING;
        }
        boolean rested = landedAt == Long.MIN_VALUE || now - landedAt >= GROUND_BETWEEN_FLIGHTS[phase - 1];
        if (canFly && rested && random.nextDouble() < SKY_CHANCE[phase - 1]) {
            skyOwed = true;
            return Wish.TAKE_OFF;
        }
        if (stance == Stance.PRESS) {
            enter(Stance.RANGE, phase, now);
            return s.gap() <= CROWDED + 1 && s.backFree() ? Wish.HOP_BACK : Wish.NOTHING;
        }
        enter(Stance.PRESS, phase, now);
        return Wish.NOTHING;
    }

    /** What the stance makes of {@code move} as an opener: a share of the score the move gave itself. */
    public double weight(MoveDef move, Situation s, long now) {
        if (stance == Stance.SKY) return descending(now) ? 0 : 1;
        boolean fist = FISTS.contains(move.name), light = LIGHT.contains(move.name);
        if (stance == Stance.PRESS) {
            // Light is still his at arm's length, only rarer; the charge is how he gets there.
            return light ? .5 : move.name.equals(MikhaelMoves.DASH) ? 1.3 : 1;
        }
        if (fist) return .45;
        if (light) return 1.5;
        // A charge ends the standing off; his wings keep it.
        return move.name.equals(MikhaelMoves.DASH) ? .5 : move.name.equals(MikhaelMoves.WING_HOP) ? 1.5 : 1;
    }

    @Override
    public String toString() {
        return stance + " " + spent + "/" + budget + (skyOwed ? " sky owed" : "");
    }
}
