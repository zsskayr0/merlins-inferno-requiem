package dev.zsskayr.merlins_inferno.entity.wyvern;

/** What grown wyverns share, in numbers; what is one kind's own is in WyvernSpecies, and how it flies in FlightSpecies. Blocks, seconds and hearts' halves. */
public final class WyvernTuning {
    private WyvernTuning() {}
    // Every length below is the drawn model's: a grown one is larger by its scale.
    public static final float WIDTH = 2, HEIGHT = 2.2F;
    public static final double KNOCKBACK_RESISTANCE = 1, STEP = 1.85, FOLLOW_RANGE = 48;

    // on the ground
    public static final double WALK = 3.2, BACK = 2.4, RUN = 14, CHARGE = 14.6;
    /** Breath back, a second. */
    public static final double REST = 20;
    /** And in the air, gliding slowly. */
    public static final double GLIDE_REST = 6;

    /** Ticks one that has fallen can be saved for, and the share of its life it gets up with. */
    public static final int LIES = 1200;
    public static final float SAVED = .2F;

    // blows
    /** Each lick of the flame, four times a second, on the wing; from the ground every breath strikes harder (BreathShape). */
    public static final float BREATH = 16;
    /** The share of any breath that a player takes, or an animal that is somebody's: only a wild one ever breathes on those. */
    public static final float SPARES = .3F;
    public static final double BOLT_COST = 20, CHARGE_COST = 4;
    public static final int BREATH_BURN = 6;

    /** The wind's, of which the least fells a cow at once, by shot or by wave: a single shot in fair weather, in the rain and in a thunderstorm, and each quarter of a second of a gust. */
    public static final float[] SHOT = {45, 62, 80}, GUST = {14, 17, 20};
    /** Whatever breath it holds strikes all round it too: so far from its core, in its own size, for this share of the stream's. */
    public static final double AROUND = 6.5;
    public static final float AROUND_SHARE = .5F;
    /** The same of a frost and of a gas, which hold what they find besides. */
    public static final float FROST = 11, GAS = 9;
    /** What throws them off it then: each quarter of a second of fire, and each wave of wind. */
    public static final double FIRE_THROWS = .35, WIND_THROWS = 1.1;

    /** Quarters of a second in each wave of a gust, which strikes for all of them at once. */
    public static final float WIND_BEAT = WindPulse.EVERY / 5F;
    public static final double SHOT_COST = 10;
    /** Ticks between two shots, those the rain's charge stays after it, how many more a charged shot leaps to, and how far. */
    public static final int SHOT_WAIT = 18, CHARGE_LASTS = 200, LEAPS = 2;
    public static final double LEAP_FAR = 9;
    /** Each of the four spines off a Boreal's wings, what they cost together, ticks between two of them, and those they slow for. */
    public static final float SPINE = 26;
    public static final double SPINES_COST = 12;
    public static final int SPINES_WAIT = 36, SPINE_SLOWS = 60;
    /** The spikes its held breath raises: what one strikes for that comes up right under somebody, and at every touch after that. */
    public static final float SPIKES = 24, SPIKE_TOUCH = 8;
    /** Ticks that they stand, those a touch slows for, and those something small is held for. */
    public static final int SPIKES_LAST = 300, SPIKE_SLOWS = 40, SPIKES_HOLD = 200;
    /** A Verdant's thorns: what they strike for, so far round where they fall, what they cost, ticks between two throws, and those they root for; and those its gas roots for once it is gone. */
    public static final float THORNS = 40;
    public static final double THORNS_WIDE = 5, THORNS_COST = 12;
    public static final int THORNS_WAIT = 36, THORNS_HOLD = 100, GAS_HOLD = 60;
    /** From the start of the swing of its tail to the thorns' leaving it, in ticks. */
    public static final int THORNS_LOOSE = 9;
    /** How long it is out of sight, how long before it can be again, and from the asking to its going. In ticks. */
    public static final int VEIL_LASTS = 800, VEIL_RESTS = 240, VEIL_DRAWS = 7;
    /** How much of its colours a page still shows its own rider; and in the world, where it is in pencil, how much darker what is behind it is. */
    public static final float VEIL_SHOWS = .35F, VEIL_DIMS = .3F;
    /** The cut of its wings, across: tip to tip with them half open. */
    public static final double CUT_HALF = 6.5 / 1.2155;
    /** Throwing itself aside, and how many ticks nothing touches it meanwhile. */
    public static final double DODGE_COST = 15;
    public static final int UNTOUCHED = 6;

    // paying with life: health for each point of breath it did not have, and more the longer it goes on
    public static final double LIFE_PER_BREATH = 2.5, LIFE_FLOOR = .25;
    public static final int LIFE_GROWS_OVER = 400;

    // the drawn body, in blocks over its feet and ahead of its middle
    /** The point the flying body turns about: model (0, 25.5, -3). */
    public static final double CORE_UP = 25.5 / 16, CORE_AHEAD = 3 / 16.0;
    /** How far from its feet any of it may be, in blocks for one of size 1, by the length of its body. */
    public static double reachAround(double length) { return Math.max(10, length * .9); }
    /** How high a take-off clip lifts it before the flight takes over. */
    public static final double LEAP = 54 / 16.0;

    /** The breath that throws it through the barrier. */
    public static final String BOLT = "fire_bolt";
    /** Seconds into a breath on the wing before there is flame, and those of the bolt's left after the last of it. */
    public static final double DRAWING = dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim.DRAW;
    public static final double SPENT = .45;
}
