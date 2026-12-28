package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;

/**
 * Every number of the Krandal's balance in one place: the species base as constants, and one individual's own values
 * (the base with its traits applied) as an instance. Movement, breath, combat, taming and the profile all read from
 * here, so a reading on the profile is the value in play. Pure Java, no game state.
 *
 * <p>Paces are blocks a tick, stamina is tenths of a point, time is ticks.
 */
public final class KrandalTuning {
    public static final String SPECIES = "krandal";

    // ---- body
    public static final double MAX_HEALTH = 300, BITE_DAMAGE = 22, ARMOR = 16, TOUGHNESS = 8, KNOCKBACK_RESISTANCE = .9,
            FOLLOW_RANGE = 48, STEP_HEIGHT = 1.1;
    /** The box that meets the world, and where the rider sits: mount_anchor, 32.5 high and 3 behind the origin. */
    public static final float WIDTH = 2.4F, HEIGHT = 2F;
    /**
     * The rider lies on the thorax, between the shoulders: this high and this far ahead of the body's middle (in the
     * model, 33.5 up and 28 forward on the thorax bone). A second rider takes the old place on the back, mount_anchor.
     */
    public static final double SEAT_HEIGHT = 2.1, SEAT_AHEAD = 1.75, PILLION_HEIGHT = 1.95, PILLION_BACK = .6;

    // ---- land: heavy, short bursts
    public static final double CREEP = .55 / 20, WALK = 1.5 / 20, LAND_SPRINT = 4.6 / 20, BACKPEDAL = .8 / 20;
    public static final double LAND_ACCELERATION = .006, LAND_BURST = .016, LAND_COAST = .012, LAND_BRAKE = .03;
    public static final double LAND_TURN = 5, LAND_SPRINT_TURN = 3, LAND_PIVOT = 3.5;

    // ---- lava: where it lives
    public static final double SWIM_SLOW = 5.4 / 20, SWIM = 20.0 / 20, SWIM_FAST = 41.0 / 20, BURST = 60.0 / 20;
    public static final double SWIM_ACCELERATION = .095, SWIM_SURGE = .165, SWIM_EASE = .014, SWIM_BRAKE = .07;
    /** What a glide keeps of its pace each tick with no input: it carries on a long way. */
    public static final double GLIDE_KEEP = .988;
    public static final double SWIM_TURN = 11, SWIM_FAST_TURN = 8.5, SWIM_PIVOT = 9, CARVE_TURN = 14;
    /** A carve begins past this bend at speed; a reversal past the second is a snap turn. */
    public static final double CARVE_BEND = 30, SNAP_BEND = 120, SNAP_MIN_PACE = .55, SNAP_KEEP = .985;
    public static final int SNAP_TICKS = 14, BURST_TICKS = 23, BURST_COOLDOWN = 60;
    public static final double ASCEND = .30, DIVE = .34, VERTICAL_RUSH = 1.4, VERTICAL_EASE = .05;
    /** Leaving the surface in a leap: the pace it takes, and the lift it gives. */
    public static final double BREACH_PACE = 1.35, BREACH_LIFT = .58;
    /** Its feet sit this far under the surface when it floats; deeper than the second it is submerged. */
    public static final double FLOAT_DEPTH = 1.45, DEEP_BELOW = 2.6, WADE_DEPTH = 1.3;
    /** Fallen in the lava: how fast it comes up to the surface and is carried to the bank, blocks a tick, and how far off a bank it is carried to. */
    public static final double FLOATS_UP = .07, DRIFT = .04;
    public static final int DRIFT_REACH = 24;
    /** On the bed of the lava it walks, at its land paces: this much of its swim, and this near the floor counts as on it. */
    public static final double BED_PACE = WALK / SWIM, BED_REACH = .2;
    /** In water it is out of its element. */
    public static final double WATER_PACE = 4.0 / 7;

    // ---- breath
    public static final int STAMINA = 3200, LAND_SPRINT_COST = 5, SWIM_FAST_COST = 1, VERTICAL_COST = 1, BURST_COST = 150,
            ROLL_COST = 150, WINDED_TICKS = 70;
    public static final int REST_RECOVERY = 12, EASY_RECOVERY = 6, CRUISE_RECOVERY = 2;

    // ---- the roll
    public static final float ROLL_DAMAGE = 9, ROLL_PREY_FACTOR = 1.5F, ROLL_BONDED = 1.5F;
    /**
     * Held, the roll goes on like the Hyde's charge: this much breath a tick on top of what starting it cost, and in
     * lava this much of its fast swim for as long as it turns.
     */
    public static final int ROLL_BURN = 5;
    /**
     * How long it can be kept rolling before whoever rides it turns queasy, in ticks, by the stage of the bond: Uneasy,
     * Tolerant, Friends, Loyal. Bonded, a rider has learnt to turn with it and never does. The nausea lasts the second
     * number, renewed for as long as the roll goes on.
     */
    /**
     * Ridden in lava it never stops by itself: it cruises until it is braked. Kicking drives it from the swim to the
     * fast swim and on up to the burst, for this much breath a tick past the fast swim.
     */
    public static final int KICK_BURN = 2;
    public static final double KICK_SURGE = .07;
    /**
     * The roll key held in lava is its sporting way of going: the roll's pace for as long as it is held, a roll every
     * so many ticks instead of one long turning, and a looser hand on it: it turns this much quicker, climbs and dives
     * this steep, and leaps further.
     */
    /** A roll comes on any tick with one chance in this many: about that long apart, but never to a count. */
    public static final int SPORT_ROLL_EVERY = 200;
    /**
     * How much of the view's rush a pace is worth: gently up to the fast swim, steeply past it, so that the burst and
     * its sporting way of going are seen for what they are and not as a little more of the same.
     */
    public static final float RUSH_CRUISE = .55F, RUSH_PAST = 2.6F;
    public static final double SPORT_TURN = 1.45, SPORT_CLIMB = 90, SPORT_KICK = 1.15;
    /**
     * Leaping like a dolphin: climbing through the surface at this pace and this steeply or more, it goes out of the
     * lava with the lift it has, up to the most, and falls back in. Slower or shallower, it stays at its float line.
     */
    public static final double LEAP_PACE = SWIM * .9, LEAP_RISE = .22, LEAP_MOST = .8, LEAP_SPORT = 1.1, LEAP_SPORT_GAIN = 1.2;
    public static final int[] ROLL_QUEASY = {60, 100, 160, 240};
    public static final int ROLL_NAUSEA = 160;
    /** Ticks of rolling before nausea at this stage of the bond, or -1 for never. */
    public static int queasyAfter(int stage) { return stage < 0 || stage >= ROLL_QUEASY.length ? -1 : ROLL_QUEASY[stage]; }
    public static final double ROLL_BOOST = 1.4, ROLL_SURGE = .22, LAND_ROLL_SURGE = .04;
    /** How far the view has to tip before it climbs or dives, and where it does so at full rate, in degrees. */
    public static final double TILT_DEAD = 5, TILT_FULL = 80;
    /** The steepest line it swims when the view is tipped all the way, in degrees, and how fast it comes onto a new line. */
    public static final double TILT_CLIMB = 90, TILT_EASE = .2;
    /**
     * How it is seen to ride, drawing only. It leans into a turn by this many degrees for each degree it turns in a
     * tick, more the faster it goes, up to the limit; the view rolls with a share of that, pulls back and opens up
     * with its pace.
     */
    public static final float BANK_SLOW = 2.5F, BANK_FAST = 5F, BANK_MOST = 55, BANK_EASE = .22F;
    /**
     * The view has weight: in a turn it swings out wide of the animal, by this many blocks for each degree turned in a
     * tick at a fast swim, and comes back on a spring loose enough to carry it past the middle and settle.
     */
    public static final float SWAY = .55F, SWAY_MOST = 4.5F, SWAY_SPRING = .07F, SWAY_DAMP = .2F;
    /**
     * The same up and down: pulled up into a climb the view is left low, tipped over into a dive it is left high, by
     * this many blocks for each degree the line turns in a tick. And the body comes to its line on a spring of its
     * own, a little past it and back.
     */
    /**
     * Climbing or diving steeply the view from behind would sit in its tail, under it: it is carried out over the
     * animal's back instead, by this many blocks when it goes straight up or down, so the rider stays on top of it.
     */
    public static final float VIEW_OVER = 4.5F;
    /**
     * Swimming at the surface it stays there: a glance down does not take it under. The dive key does, or the view
     * turned down this far of its whole tilt (about 45 degrees), or coming down out of a leap, for this many ticks
     * after the air. Once under, the view rules as ever.
     */
    public static final float SURFACE_DIVE = .55F;
    public static final int LEAP_DIVE = 15;
    public static final float HEAVE = .5F, HEAVE_MOST = 3.5F, PITCH_SPRING = .13F, PITCH_DAMP = .42F;
    public static final float VIEW_ROLL = .22F, VIEW_ROLL_MOST = 12, VIEW_BACK = .3F, VIEW_OPEN = .16F;
    public static final int ROLL_COOLDOWN = 20;
    public static final double ROLL_REACH = 2.6, ROLL_DRIFT = .22;

    // ---- prey in the jaws
    public static final int SEIZE_HOLD = 60, SEIZE_HOLD_PLAYER = 40, SEIZE_COOLDOWN = 160;
    public static final float SEIZE_CRUSH = 3, SEIZE_MAX_WIDTH = 1.6F, SEIZE_MAX_HEALTH = 120;

    // ---- taming by submission
    public static final int TAMING_CYCLES = 3;
    /** Health share it yields at, what it keeps under a blow that would kill it, and what each meal gives back. */
    public static final float SUBMIT_AT = .20F, SUBMIT_FLOOR = .06F, RESET_HEALTH = .60F, TAMED_HEALTH = .50F;
    public static final float[] RECOVER_TO = {.55F, .45F};
    /** The challenger's share of a cycle's damage for it to yield to them, and how long it waits to be fed. */
    public static final float CHALLENGER_SHARE = .60F;
    public static final int SUBMIT_WINDOW = 600, DUEL_MEMORY = 1200;
    public static final double CHALLENGER_RANGE = 48, FEED_RANGE = 9;

    // ---- lying up. Left to itself by the lava, a tamed one finds a bank and lies on it.
    /** Ticks at ease before it thinks of it, between two looks for a bank, and the most it gives itself to get there. */
    public static final int LAZE_AFTER = 300, LAZE_LOOK = 60, LAZE_WALK = 500;
    /** How far it will go for a bank, and how far from lava a bank may be. */
    public static final int LAZE_RANGE = 18, LAZE_SHORE = 3;

    // ---- the wild
    public static final int SPAWN_INTERVAL = 200, SPAWN_CHANCE = 6, SPAWN_ATTEMPTS = 6, SPAWN_CAP = 2, SPAWN_COOLDOWN = 4800;
    public static final double SPAWN_MIN_RADIUS = 32, SPAWN_EXTRA_RADIUS = 40, SPAWN_CAP_RADIUS = 96, SPAWN_CLEARANCE = 24;
    public static final int SPAWN_DEPTH = 5, SPAWN_RUN = 8;
    public static final double HOME_RANGE = 28, LAND_PURSUIT = 22;

    public static final KrandalTuning BASE = new KrandalTuning(StatSheet.NONE);

    private final StatSheet sheet;
    private final int capacity, rollCost;
    /** Its size, the drawn model being 1: a larger one has more breath, hits harder and swims a little faster. */
    private final double size;

    private final double spirit;

    public KrandalTuning(StatSheet sheet) { this(sheet, 1); }
    public KrandalTuning(StatSheet sheet, double size) { this(sheet, size, 1); }
    /** {@code spirit}: how well it goes by the company it has, 1 being as ever. */
    public KrandalTuning(StatSheet sheet, double size, double spirit) {
        this.spirit = spirit;
        this.sheet = sheet;
        this.size = size;
        capacity = (int) Math.round(STAMINA * KrandalAge.breath(size) * sheet.multiplier(MAX_STAMINA));
        rollCost = (int) Math.round(ROLL_COST * sheet.multiplier(CHARGE_COST));
    }

    public StatSheet sheet() { return sheet; }
    public double multiplier(CreatureStat stat) { return sheet.multiplier(stat); }
    public int capacity() { return capacity; }
    /** Where the Hyde has its charge the Krandal has its roll: Relentless makes it cheaper. */
    public int rollCost() { return rollCost; }
    /** What keeping the roll going costs: the same trait moves it. */
    public double rollBurn() { return sheet.multiplier(CHARGE_COST); }
    /** Top pace of every hard effort: the run on land, the fast swim and the burst. */
    public double speed() { return sheet.multiplier(SPRINT_SPEED) * KrandalAge.pace(size) * spirit; }
    public double acceleration() { return sheet.multiplier(ACCELERATION); }
    public double braking() { return sheet.multiplier(BRAKING); }
    public double turn() { return sheet.multiplier(TURN_CONTROL); }
    /** How much of a glide, a carve or a snap turn's pace is kept. */
    public double keep(double retained) { return 1 - (1 - retained) / sheet.multiplier(MOMENTUM_RETENTION); }
    /** Land is poor ground to it: a better grip closes part of the gap, as it does for a Hyde on ice. */
    public double landPace() { return 1 + (sheet.multiplier(GRIP) - 1) * .5; }
    public double locomotion() { return sheet.multiplier(LOCOMOTION_COST); }
    /** Diving and rising hard: the Hyde's climbing, in a creature of the depths. */
    public double vertical() { return sheet.multiplier(CLIMB_COST); }
    /** The leap out of the lava and the lunge: the Hyde's jump. */
    public double breach() { return sheet.multiplier(JUMP_POWER); }
    public double recovery() { return sheet.multiplier(STAMINA_RECOVERY); }
    public double healing() { return sheet.multiplier(HEALING); }
    public double strength() { return sheet.multiplier(ATTACK_DAMAGE) * KrandalAge.bite(size); }
}
