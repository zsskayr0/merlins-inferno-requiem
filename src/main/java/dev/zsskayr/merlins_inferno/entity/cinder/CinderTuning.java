package dev.zsskayr.merlins_inferno.entity.cinder;

/** Every Cinder balance and feel number in one place. Distances are blocks, speeds blocks/tick, turns degrees/tick. */
public final class CinderTuning {
    private CinderTuning() {}

    // Attributes.
    public static final double MAX_HEALTH = 60;
    public static final double ATTACK_DAMAGE = 12;
    public static final double ARMOR = 4;
    public static final double MOVEMENT_SPEED = .3;
    public static final double FOLLOW_RANGE = 28;
    public static final int XP_REWARD = 18;
    /** A target further than this is dropped even if a target goal still holds it. */
    public static final double TARGET_LEASH = 40;

    // Lava swimming.
    public static final double SWIM_SPEED = .15;
    public static final double CHASE_SPEED = .24;
    public static final double RETREAT_SPEED = .23;
    public static final float SWIM_TURN = 1.5F;
    public static final float RETREAT_TURN = 2F;
    /** Turn rate reached when the goal is far behind the head, so the serpent does not loop wide forever. */
    public static final float SWIM_TURN_MAX = 4F;
    /** Lining up for a strike: the head swings onto the target. */
    public static final float LINE_UP_TURN = 5F;
    /** Fraction of cruising speed kept while the heading is badly misaligned. */
    public static final double MISALIGNED_SPEED = .35;
    public static final double VELOCITY_RESPONSE = .2;
    /** Turning has inertia: the yaw rate eases toward error x gain, capped by the call's turn rate. */
    public static final float TURN_GAIN = .22F, TURN_ACCEL = .35F;
    /** The course the body travels trails the head's heading, so the head visibly leads every turn. */
    public static final double TRAVEL_FOLLOW = .16;
    /** Tightest curve the body's path takes, blocks; below TURN_MIN_SPEED it still creeps round this slowly. */
    public static final double TURN_RADIUS = 2.6, TURN_MIN_SPEED = .02;
    /** The head pitches with its course. */
    public static final float PITCH_FOLLOW = 3F, SWIM_PITCH_MAX = 40F;
    public static final double CRUISE_DEPTH = 1.35;
    public static final double CRUISE_BOB = .2;
    public static final double RETREAT_DEPTH = 6.0;
    /** Roaming dives: between these depths, held a while, sometimes up at the surface instead. */
    public static final double DIVE_MIN = 3, DIVE_MAX = 12, DEPTH_SURFACE_CHANCE = .3;
    public static final int DEPTH_HOLD_MIN = 80, DEPTH_HOLD_EXTRA = 160;
    /** Hunting: deep while far, rising over this range to strike from just under the surface. */
    public static final double STALK_DEPTH = 5, STALK_FAR = 26, STALK_NEAR = 12;
    /** Kept between the body and the bottom of the lava. */
    public static final double DEPTH_FLOOR_CLEARANCE = 1.3;
    /** Depth easing: stiffness and the most it changes in a tick (blocks). */
    public static final double DEPTH_STIFFNESS = .004, DEPTH_RATE = .07;
    /** How far below a column's surface the lava is sounded. */
    public static final int DEPTH_SOUNDING = 16;
    public static final double ORBIT_RADIUS = 7;
    public static final double ORBIT_RATE = .012;
    public static final int GOAL_REFRESH_CHASE = 5;
    public static final int GOAL_REFRESH_ROAM = 10;
    public static final int ROAM_MIN_TICKS = 60;
    public static final int ROAM_EXTRA_TICKS = 80;
    /** Ticks against a bank before the serpent gives up on its current goal. */
    public static final int BLOCKED_GIVE_UP = 20;

    // Physics.
    public static final double LAVA_DRAG_H = .90;
    public static final double LAVA_DRAG_V = .85;
    public static final double AIR_DRAG = .99;
    public static final double GRAVITY = .08;
    /** Vanilla stone friction (0.6 * 0.91). Without it a landing leap slid for twenty blocks. */
    public static final double GROUND_FRICTION = .546;

    // Land.
    public static final double CRAWL_SPEED = .03;
    public static final double CRAWL_COLD_SLOWDOWN = 850;
    public static final double CRAWL_MIN_FACTOR = .3;
    public static final float CRAWL_TURN = 2F;
    /** Fraction of the crawl kept while turning hard: it curves forward rather than pivoting. */
    public static final double CRAWL_TURNING_SPEED = .4;
    public static final float LAND_TRACK_TURN = 4F;
    public static final int PATH_SEARCH_INTERVAL = 40;
    public static final int LAVA_SEARCH_RADIUS = 14;
    public static final int LAVA_SEARCH_DEPTH = 5;
    /** A ready (or nearly ready) stranded Cinder holds its ground and tracks a target this close to its head. */
    public static final double LAND_ENGAGE_RANGE = 8;
    public static final int LAND_ENGAGE_COOLDOWN = 20;
    public static final int COOLING_POSE_START = 200;

    // Combat.
    public static final int FIRST_ATTACK_DELAY = 40;
    public static final int ATTACK_COOLDOWN = 100;
    public static final int ATTACK_COOLDOWN_JITTER = 61;
    public static final int MIN_LOADED_COOLDOWN = 20;
    public static final float MIN_ATTACK_HEALTH = 12;
    public static final float RETREAT_HEALTH_FRACTION = .4F;
    public static final double LAVA_STRIKE_RANGE = 10;
    public static final double LAVA_STRIKE_MAX_RISE = 5;
    public static final double LAND_STRIKE_RANGE = 4.5;
    /** Strikes only start with the target in front; otherwise the serpent lines up first. */
    public static final float LAVA_STRIKE_CONE = 40F;
    public static final float LAND_STRIKE_CONE = 50F;
    /** Rotation toward the aim during an attack's wind-up. */
    public static final float WINDUP_TURN = 6F;
    public static final int DIVE_AFTER_LAVA_ATTACK = 70;
    public static final int DIVE_AFTER_HURT = 80;

    // Strikes: the head flies a spline out of the lava (or off the ground) and back, and the body
    // follows through the same hole, so only an arch of the spine ever shows (CinderLunge).
    /** Wind-up before launch; also the commit age, after which a hit no longer staggers the strike. */
    public static final int LEAP_WINDUP = 10, DASH_WINDUP = 6, LAND_WINDUP = 8;
    /** Safety caps on a strike's length; a strike normally ends when its path does. */
    public static final int LEAP_TIMEOUT = 70, DASH_TIMEOUT = 60, LAND_TIMEOUT = 50;
    /** Flight speeds, blocks/tick. The head eases through the bite so it reads, then plunges. */
    public static final double LEAP_SPEED = .85, DASH_SPEED = .95, LAND_LUNGE_SPEED = .7;
    public static final double BITE_SPEED = .55;
    public static final double STRIKE_ACCEL = .14;
    /** Pulling back along its own path, for strikes that cannot carry on into lava. */
    public static final double RETRACT_SPEED = .6, RETRACT_ACCEL = .1;
    public static final int RETRACT_HOLD = 2;
    /** Arc length either side of the bite point in which the jaws close. */
    public static final double BITE_REACH = 1.6;
    /** Steepness of the breach out of the lava and of the plunge back in (rise per block forward). */
    public static final double BREACH_RISE = 1.5, PLUNGE_DROP = 1.6, LAND_LUNGE_RISE = .3;
    /** Second try when the first breach would clip a bank's lip: out of the lava almost straight up. */
    public static final double STEEP_BREACH_RISE = 3.5;
    /** Snout ahead of and above the root: the root is aimed this far short so the jaws meet the prey. */
    public static final double SNOUT_REACH = .5, SNOUT_RISE = .45;
    /** Where the head dives back in past the prey: this fraction of the approach, clamped. */
    public static final double EXIT_FACTOR = .8, EXIT_MIN = 3.5, EXIT_MAX = 7;
    public static final double STRIKE_MIN_RANGE = 3.5;
    /** Wind-up drift: the lava breach sinks and stalks forward; the land strike coils back. */
    public static final double STRIKE_SINK = -.07, STRIKE_STALK = .12, LAND_COIL = .035;
    /** Knocked this far off its path (a wall, a block placed mid-flight), a strike gives up. */
    public static final double STRIKE_DEVIATION = 1.25;
    public static final float STRIKE_PITCH_MAX = 60F;
    public static final float LEAP_BITE = 1F, DASH_BITE = .75F, LAND_BITE = .75F;
    /** Strikes come in bursts of alternating breaches, each from the other side, then a long rest. */
    public static final int BURST_MIN = 2, BURST_EXTRA = 3;
    public static final int BURST_COOLDOWN = 30, BURST_COOLDOWN_JITTER = 21;
    public static final int DIVE_BETWEEN_STRIKES = 18;
    public static final double ALTERNATE_SHIFT = 1.4;
    public static final int FAILED_STRIKE_COOLDOWN = 15;

    public static final double BITE_PART_INFLATE = .55, BITE_SWEEP_INFLATE = .65;
    public static final double BITE_KNOCKBACK = .85;
    public static final int LAVA_PULL_RADIUS = 10, LAVA_PULL_DEPTH = 4;

    public static final int CONTACT_INTERVAL = 20;
    public static final float CONTACT_DAMAGE = 4;

    // Body (CinderBody). Distances are blocks along the spine from the head.
    /** Path the head lays: point spacing, longest straight step before it is smoothed, slack kept past the tail. */
    /** Slack covers the longest strike that pulls back down its own path, so its return finds the body still there. */
    public static final double TRAIL_SPACING = .2, TRAIL_MAX_STEP = .35, TRAIL_SLACK = 12, TRAIL_TELEPORT = 6;
    /** Backing up: how much recent path is searched, and how close to it a step must land to count as going back. */
    public static final double BACKTRACK_REACH = 4, BACKTRACK_SNAP = .3;
    /** A step more than this far against the path's course (cosine; about 107 degrees) is a recoil, slid back down the track. */
    public static final double RECOIL_COS = .3;
    /** Corners in the last CORNER_REACH blocks of path sharper than CORNER_LIMIT degrees are rounded off. */
    public static final double CORNER_LIMIT = 18, CORNER_REACH = 3, CORNER_COS = Math.cos(Math.toRadians(CORNER_LIMIT));
    /** Lateral swimming wave, travelling from head to tail, faster than the body moves. */
    public static final double WAVE_LENGTH = 7.5, WAVE_SPEED_IDLE = .045, WAVE_SPEED_GAIN = 1.3;
    public static final double SWIM_AMPLITUDE = .32, FAST_AMPLITUDE = .48, STRIKE_AMPLITUDE = .1;
    public static final double CRAWL_AMPLITUDE = .42, REST_AMPLITUDE = .1;
    /** Share of the wave the head keeps: it steadies while the tail sweeps. */
    public static final double HEAD_AMPLITUDE = .12;
    /** Slow vertical humps that lift arches of the spine through the surface. */
    public static final double HUMP_LENGTH = 10, HUMP_HEIGHT = .3, FAST_HUMP_HEIGHT = .42, HUMP_SPEED_IDLE = .02, HUMP_SPEED_GAIN = .9;
    /** How much neck a gesture's lift raises (cinder.gestures.json sets how high), and its S-coil's reach. */
    public static final double LIFT_REACH = 4.2, COIL_REACH = 4.5;
    /** Share of a gesture's lift lost while crawling at full speed. */
    public static final double CRAWL_LIFT_LOSS = .65;
    /** Stranded and stuck: it writhes in place, the wave running this much faster than at rest. */
    public static final double WRITHE_AMPLITUDE = .3, WRITHE_SPEED = .06;
    /** How far below the spine the ground is looked for before a stretch of body hangs free. */
    public static final double GROUND_PROBE = 4;
    /** How fast the body settles onto the ground on landing, and lifts off it in lava. */
    public static final double GROUND_DRIVE_RATE = .12;
    /** How fast a stretch of body left in the air drops onto the ground, blocks a tick. */
    public static final double GROUND_FALL = .35;
    /** Steepest the body hangs over an edge (drop per block of reach): it drapes in a curve instead of folding. */
    public static final double DRAPE_SLOPE = .6;
    /** Share of the head's look each neck vertebra takes, so the head turns first and the neck bends after it. */
    public static final double[] NECK_FOLLOW = {.55, .3, .12};
    /** Most a vertebra turns against its neighbour, degrees: tight curls, never a hairpin. */
    public static final double BEND_LIMIT = 28;
    /** The head turns at most this far from the body behind it; further, it swims or crawls round in an arc. */
    public static final float HEAD_TWIST = 70F;
    /** Degrees a tick the head is drawn back when it went past HEAD_TWIST, and the most a strike re-aims it at launch. */
    public static final float TWIST_RETURN = 6F, ALIGN_TURN = 8F;
    /** Path behind the neck that says where the body points. */
    public static final double COURSE_REACH = 1.5;
    /** Share of the crawl speed the cobra creeps at to swing round to prey behind it. */
    public static final double COBRA_CREEP = .5;
    /** Lean into turns, degrees per (radian of turn per block), and its cap. */
    public static final double BANK_GAIN = 14, BANK_MAX = 20;
    /** Gestures that travel down the body: a jolt's speed (blocks a tick) and swing rate, and the roll and sag's speed. */
    public static final double RIPPLE_SPEED = 1.4, RIPPLE_FREQUENCY = .5, ROLL_WAVE = .7;
    /** Critically damped drives for every layer weight: per-tick angular frequency. */
    public static final double DRIVE_RATE = .14;
    /** The jaw at rest and its breathing, degrees (negative opens); gestures add to it. */
    public static final float JAW_REST = -5, JAW_BREATH = 1.5F;

    // Reactions.
    public static final int HURT_REACTION_COOLDOWN = 25;
    public static final double HURT_RECOIL = .35;
    public static final double HURT_SINK = -.08;

    // Vitals.
    public static final float HEAL_AMOUNT = 3;
    public static final float FREEZE_DAMAGE = 2;

    // Natural spawning (CinderSpawnHandler): any Oblivion biome, wherever the spot is deep lava.
    // Lava in the Oblivion should feel infested, the volcanoes most of all.
    public static final int SPAWN_INTERVAL = 80;
    /** One in this many per eligible player per pass. */
    public static final int SPAWN_CHANCE = 1;
    public static final int SPAWN_ATTEMPTS = 48;
    public static final int SPAWN_PLAYER_COOLDOWN = 400, SPAWN_PLAYER_COOLDOWN_JITTER = 401;
    public static final double SPAWN_MIN_RADIUS = 24, SPAWN_EXTRA_RADIUS = 40;
    /** No player this close to the spawn point, so none pops into view. */
    public static final double SPAWN_PLAYER_CLEARANCE = 24;
    public static final double SPAWN_CAP_RADIUS = 96;
    public static final int SPAWN_CAP = 8;
    public static final double SPAWN_SPACING = 12;
    /** On a volcano (out to this share of its radius): a nest. Shorter wait, more per pass, a higher cap, packed closer. */
    public static final double VOLCANO_REACH = 1.25;
    public static final int VOLCANO_COOLDOWN = 100, VOLCANO_COOLDOWN_JITTER = 101;
    public static final int VOLCANO_PER_PASS = 4, VOLCANO_CAP = 24;
    public static final double VOLCANO_SPACING = 6;
    /** Share of the attempts thrown into the crater's lava lake rather than around the player. */
    public static final double VOLCANO_CRATER_SHARE = .75;
    /** How far above the player the search for lava starts; a crater sits high over its flanks. */
    public static final int SPAWN_SCAN_UP = 16, VOLCANO_SCAN_UP = 160;
    /** Straight run of two-deep lava the body needs along its heading. */
    public static final int SPAWN_LAVA_RUN = 7;

    // Effects.
    public static final int WAKE_INTERVAL = 5;
}
