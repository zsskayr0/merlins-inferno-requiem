package dev.zsskayr.merlins_inferno.entity.courser;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLegs;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;

/**
 * Every number of the Courser's balance in one place: the species as constants, and one individual's own values as an instance.
 * It is the mount from before the Hyde, and slower than that in everything. The males are the faster ones, the females carry more, last
 * longer and trust sooner. Pure Java, no game state. Paces are blocks a tick, stamina is tenths of a point, time is ticks.
 */
public final class CourserTuning {
    public static final String SPECIES = "courser";

    // ---- body
    public static final double HEALTH = 60, HER_HEALTH = 72, DAMAGE = 9, HER_DAMAGE = 6, ARMOR = 3, KNOCKBACK_RESISTANCE = .4, FOLLOW_RANGE = 40, STEP_HEIGHT = 1.1;
    /** The box that meets the world, and the two seats: how high, and how far ahead of the middle. */
    public static final float WIDTH = 1.4F, HEIGHT = 1.85F;
    /** How much further back than the front seat of the Great Monster Saddle the only seat of the Monster Saddle is, along its back and in the model's units. */
    public static final float SEAT_BACK = 4.5F;
    public static final double SEAT_HEIGHT = 1.572, SEAT_AHEAD = .25, FRONT_HEIGHT = 1.6, FRONT_AHEAD = .53, PILLION_HEIGHT = 1.52, PILLION_AHEAD = -.22;
    /** How deep it stands in the water that it swims in. */
    public static final double FLOATS = 1.1;

    // ---- its paces, of a male and of a female: the first two on two legs, the other two on four
    private static final double[] WALK = {2.2 / 20, 2.1 / 20}, TROT = {6.4 / 20, 6.0 / 20}, RUN = {13.0 / 20, 12.0 / 20}, SPRINT = {21.0 / 20, 19.0 / 20};
    public static final double BACK = 1.2 / 20, WEARY = 1.25 / 20, SWIM = 4.5 / 20, SWIM_FAST = 6.5 / 20;
    /** From this pace on it goes on all fours, and under the second it rises again. */
    public static final double DOWN_AT = 8.6 / 20, UP_AT = 7.6 / 20;
    /** What it gains in a tick up to a run, and past it; what it loses by itself, held back, and when it only slows. */
    public static final double GAIN = .034, SPRINT_GAIN = .009, COAST = .035, BRAKE = .085, EASE = .03;
    /** Degrees it turns in a tick: standing, at a trot, at a run, at a sprint. */
    private static final double[] TURNS = {13, 10, 6.5, 4.6};
    /** Of the height that a bound of the Hyde's has: from one block to four. */
    public static final double LEAP = .5;
    /** Blocks that it falls without any harm, and what is left of the harm after that. */
    public static final float SAFE_FALL = 7, FALL_SHARE = .5F;

    // ---- breath
    public static final int STAMINA = 2400, WINDED_TICKS = 80, LEAP_COST = 45, BLOW_COST = 60;
    public static final double HER_BREATH = 1.15, RUN_COST = 1.6, SPRINT_COST = 7, SWIM_COST = 3;
    public static final int REST_RECOVERY = 12, EASY_RECOVERY = 7, TROT_RECOVERY = 3;

    // ---- what it carries
    public static final int ROWS = 3, HER_ROWS = 5;
    /** The share of its pace that a full load costs a male; a female does not feel it. */
    private static final double HEAVY = .10;

    // ---- blows
    /** Ticks into the toss of its head at which it lands, and to the next one. */
    public static final int TOSS_LANDS = 9, TOSS_REST = 34;
    /** A male that runs somebody down: how fast it has to be, how much harder that hits, and ticks to the next. */
    public static final double RAM_FROM = 9.0 / 20, RAM = 1.6;
    public static final int RAM_REST = 60;

    // ---- the wild
    /** Blocks from which the herd bolts, and how far; and how far it keeps from the middle of it. */
    public static final double BOLTS_AT = 11, BOLTS = 30, HERD = 9;
    /** Ticks it stays in one place, at the least and over that; and how far it goes to the next. */
    public static final int CAMPS = 4800, CAMPS_MORE = 7200;
    public static final double MOVES = 56, MOVES_MORE = 56;

    public static final CourserTuning BASE = new CourserTuning(StatSheet.NONE);

    private final StatSheet sheet;
    private final double size, spirit;
    private final int sex, capacity;
    /** How much of its load is taken up, 0 to 1. */
    private final double load;

    public CourserTuning(StatSheet sheet) { this(sheet, 1, false, 1, 0); }
    /** {@code spirit}: how well it goes by the company it has, 1 being as ever. */
    public CourserTuning(StatSheet sheet, double size, boolean female, double spirit, double load) {
        this.sheet = sheet;
        this.size = size;
        this.spirit = spirit;
        this.load = load;
        sex = female ? 1 : 0;
        capacity = (int) Math.round(STAMINA * (female ? HER_BREATH : 1) * CourserAge.breath(size) * sheet.multiplier(MAX_STAMINA));
    }
    public CourserTuning with(double spirit, double load) { return new CourserTuning(sheet, size, sex == 1, spirit, load); }

    public StatSheet sheet() { return sheet; }
    public double multiplier(CreatureStat stat) { return sheet.multiplier(stat); }
    public int capacity() { return capacity; }
    /** What its size, its company and its load make of any pace of it. */
    private double swift() { return CourserAge.pace(size) * spirit * (sex == 1 ? 1 : 1 - HEAVY * Math.clamp(load, 0, 1)); }
    public double walk() { return WALK[sex] * swift(); }
    public double trot() { return TROT[sex] * swift(); }
    public double run() { return RUN[sex] * swift(); }
    public double sprint() { return SPRINT[sex] * swift() * sheet.multiplier(SPRINT_SPEED); }
    /** How large its paces are beside those of a grown one: where it goes down on all fours. */
    public double stride() { return CourserAge.pace(size); }
    public double turn(double pace) {
        double[] at = {0, trot(), run(), sprint()};
        int i = 0;
        while (i < 2 && pace > at[i + 1]) i++;
        double part = Math.clamp((pace - at[i]) / (at[i + 1] - at[i]), 0, 1);
        return (TURNS[i] + (TURNS[i + 1] - TURNS[i]) * part) * sheet.multiplier(TURN_CONTROL);
    }
    public double acceleration() { return sheet.multiplier(ACCELERATION); }
    public double braking() { return sheet.multiplier(BRAKING); }
    /** How much of its pace a hard turn leaves it. */
    public double keep(double kept) { return 1 - (1 - kept) / sheet.multiplier(MOMENTUM_RETENTION); }
    public double grip() { return sheet.multiplier(GRIP); }
    public double leap() { return LEAP * sheet.multiplier(JUMP_POWER) * Math.sqrt(size); }
    /** How strong a bound it goes over a hole with when it finds its own way. */
    public static final float BOUND = .25F;
    /**
     * What finding its way has to know of it (see HydeWay), {@code asked} ticks from asking to doing. It gets over a hole at a run, the narrower the smaller it is, and not at
     * all out of breath; it goes no deeper down than it takes no harm from.
     */
    public HydeLegs legs(double asked, boolean winded) {
        double grown = Math.sqrt(size);
        return new HydeLegs(trot(), run(), pace -> Math.toRadians(turn(pace)) * .85, EASE * braking() * .9, COAST * braking(), asked, winded ? 0 : (int) Math.max(0, reach() - .3), SAFE_FALL * grown - 1.5);
    }
    /** How far that bound takes it at a run, in blocks. */
    double reach() {
        var bound = HydeLocomotion.Jump.of(BOUND, leap());
        double high = 0, rise = bound.launch();
        int ticks = 0;
        do {
            high += rise;
            rise -= bound.gravity();
            ticks++;
        } while (high > 0);
        return run() * ticks;
    }
    public double locomotion() { return sheet.multiplier(LOCOMOTION_COST); }
    public double blowCost() { return BLOW_COST * sheet.multiplier(CHARGE_COST); }
    public double recovery() { return sheet.multiplier(STAMINA_RECOVERY); }
    public double healing() { return sheet.multiplier(HEALING); }
}
