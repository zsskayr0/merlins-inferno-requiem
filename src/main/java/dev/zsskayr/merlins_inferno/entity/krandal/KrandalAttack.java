package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;

/**
 * Every blow the Krandal has. Each is one clip: it lands on the clip's cue and stays live for {@link #window} ticks,
 * over a disc {@link #radius} wide whose centre lies {@link #ahead} blocks along the body and {@link #aside} to its
 * right. {@link #power} multiplies the bite; costs are tenths of stamina. The entity does the hitting; picking which
 * blow fits a moment is {@link #choose}, the same for the wild animal and for one fighting beside its owner.
 */
public enum KrandalAttack {
    //               clip                        power ahead aside radius cost rest  push  lunge
    BITE(            KrandalClip.BITE,            1.0F, 5.4,  0,   1.9,   40, 12,  .4F,  0),
    BITE_HEAVY(      KrandalClip.BITE_HEAVY,      1.8F, 5.6,  0,   2.2,   90, 24,  .9F,  0),
    LUNGE_BITE(      KrandalClip.LUNGE_BITE,      1.5F, 5.8,  0,   2.3,  110, 22,  .7F, .9),
    SEIZE(           KrandalClip.SEIZE,           1.0F, 5.5,  0,   2.0,  100, 20,   0F,  0),
    BITE_SIDE_LEFT(  KrandalClip.BITE_SIDE_LEFT,   .9F, 4.2, -3.0, 2.2,   45, 14,  .4F,  0),
    BITE_SIDE_RIGHT( KrandalClip.BITE_SIDE_RIGHT,  .9F, 4.2,  3.0, 2.2,   45, 14,  .4F,  0),
    TAIL_WHIP_LEFT(  KrandalClip.TAIL_WHIP_LEFT,  1.1F, -5.2, -2.6, 3.3,  70, 20, 1.3F,  0),
    TAIL_WHIP_RIGHT( KrandalClip.TAIL_WHIP_RIGHT, 1.1F, -5.2,  2.6, 3.3,  70, 20, 1.3F,  0),
    TAIL_SPIN(       KrandalClip.TAIL_SPIN,       1.2F, 0,    0,   8.0,  140, 30, 1.6F,  0),
    AMBUSH(          KrandalClip.AMBUSH,          2.0F, 5.4,  0,   2.8,  120, 30, 1.0F, 1.1),
    SWIM_BITE(       KrandalClip.SWIM_BITE,       1.2F, 5.6,  0,   2.2,   50, 14,  .5F, .5);

    public final KrandalClip clip;
    public final float power, push;
    /** The disc's centre in the body's own frame, blocks: ahead of its middle, and to its right. */
    public final double ahead, aside, radius;
    /** Tenths of stamina, ticks of rest after the clip, and the pace it throws itself forward with on its first tick. */
    public final int cost, rest;
    public final double lunge;

    KrandalAttack(KrandalClip clip, float power, double ahead, double aside, double radius, int cost, int rest,
                  float push, double lunge) {
        this.clip = clip;
        this.power = power;
        this.ahead = ahead;
        this.aside = aside;
        this.radius = radius;
        this.cost = cost;
        this.rest = rest;
        this.push = push;
        this.lunge = lunge;
    }

    /** The tick the blow becomes live, and for how long. */
    public int strike() { return clip.cue; }
    public int window() { return this == TAIL_SPIN ? 8 : this == TAIL_WHIP_LEFT || this == TAIL_WHIP_RIGHT ? 4 : 3; }
    public boolean live(int tick) { return tick >= strike() && tick < strike() + window(); }
    /** The spin clears everything round it except what stands against its flanks. */
    public double inner() { return this == TAIL_SPIN ? 1.2 : 0; }
    public boolean tail() { return this == TAIL_WHIP_LEFT || this == TAIL_WHIP_RIGHT || this == TAIL_SPIN; }

    /**
     * What a fight looks like from where it stands. {@code ahead} and {@code aside} place the target in the body's
     * frame (blocks ahead of its middle, and to its right), {@code reach} is the target's half width.
     */
    public record Situation(double ahead, double aside, double reach, Medium medium, boolean targetAbove, boolean targetSmall,
                            int around, double stamina, double health, Personality personality, boolean seizeReady,
                            double roll) {
        double distance(KrandalAttack attack) {
            return Math.hypot(ahead - attack.ahead, aside - attack.aside) - reach;
        }
        boolean within(KrandalAttack attack) {
            double d = Math.hypot(ahead - attack.ahead, aside - attack.aside);
            return d - reach <= attack.radius * .9 && d + reach >= attack.inner();
        }
    }

    /**
     * The blow that fits, or null when none does and it should close in or turn. Where it stands and where the target
     * is decide most of it; its temper, breath and wounds the rest. {@code roll} is a number from 0 to 1.
     */
    public static KrandalAttack choose(Situation s) {
        boolean spent = s.stamina < .15;
        boolean eager = s.personality == Personality.AGGRESSIVE || s.personality == Personality.BOLD;
        boolean wary = s.personality == Personality.CAUTIOUS || s.health < .35;
        // Hemmed in: clear the space.
        if (!spent && s.around >= 3 && s.within(TAIL_SPIN) && s.roll < (wary ? .8 : .5)) return TAIL_SPIN;
        if (s.medium == Medium.DEEP && s.targetAbove && !spent && s.within(AMBUSH)) return AMBUSH;
        if (s.medium.lava()) {
            if (s.within(SWIM_BITE)) return SWIM_BITE;
        } else if (s.within(BITE)) {
            if (spent) return BITE;
            if (s.targetSmall && s.seizeReady && s.roll < (eager ? .45 : .2)) return SEIZE;
            if (s.roll > (eager ? .6 : .82) && s.within(BITE_HEAVY)) return BITE_HEAVY;
            return BITE;
        }
        if (!spent && s.ahead > 0 && Math.abs(s.aside) < 2.2 && s.distance(LUNGE_BITE) < 3.2 && s.distance(BITE) > .6
                && s.roll < (eager ? .7 : wary ? .2 : .45)) return LUNGE_BITE;
        if (s.within(BITE_SIDE_LEFT)) return BITE_SIDE_LEFT;
        if (s.within(BITE_SIDE_RIGHT)) return BITE_SIDE_RIGHT;
        if (!spent || wary) {
            if (s.within(TAIL_WHIP_LEFT)) return TAIL_WHIP_LEFT;
            if (s.within(TAIL_WHIP_RIGHT)) return TAIL_WHIP_RIGHT;
        }
        if (!spent && s.ahead < -1 && s.within(TAIL_SPIN)) return TAIL_SPIN;
        return null;
    }

    /**
     * A rider's click: the bite for what is ahead, the side bite or the tail for what is not. With nothing in reach it
     * snaps ahead. {@code heavy} is the brake key held, {@code sweep} the walk key.
     */
    public static KrandalAttack mounted(Situation s, boolean hasTarget, boolean heavy, boolean sweep, boolean fast) {
        if (sweep) return TAIL_SPIN;
        if (hasTarget) {
            if (s.within(BITE_SIDE_LEFT) && !s.within(BITE)) return BITE_SIDE_LEFT;
            if (s.within(BITE_SIDE_RIGHT) && !s.within(BITE)) return BITE_SIDE_RIGHT;
            if (s.ahead < -1.5 && s.within(TAIL_WHIP_LEFT)) return TAIL_WHIP_LEFT;
            if (s.ahead < -1.5 && s.within(TAIL_WHIP_RIGHT)) return TAIL_WHIP_RIGHT;
        }
        if (s.medium == Medium.DEEP && s.targetAbove) return AMBUSH;
        if (heavy) return s.targetSmall && s.seizeReady && hasTarget ? SEIZE : BITE_HEAVY;
        if (s.medium.lava()) return SWIM_BITE;
        return fast ? LUNGE_BITE : BITE;
    }
}
