package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion;

/**
 * Every balance and timing number of Gevri'el's fight in one place. Ticks count from the action's tick zero and are the
 * handoff's numbers at {@link GevrielTempo#TEMPO} ({@link GevrielTempo#at}); damage is raw
 * health before mitigation and replaces the attack attribute for that action. Both sides read the timelines here, so the
 * client draws exactly the windows the server resolves.
 */
public final class GevrielTuning {
    private GevrielTuning() {
    }

    // --- Verbo da Luz (beam) ---
    public static final int BEAM_LOCK = GevrielAction.BEAM.lock;      // origin and axis frozen
    public static final int BEAM_RELEASE = GevrielTempo.at(44);       // CAST_RELEASE cue, then a short silence
    public static final int BEAM_ACTIVE_START = GevrielTempo.at(52);
    public static final int BEAM_ACTIVE_END = Math.max(GevrielTempo.at(81), GevrielTempo.at(52) + 20);
    public static final int BEAM_EMIT_END = BEAM_ACTIVE_END + 1;
    /** Ten ticks apart whatever the tempo: closer pulses would fall inside the victim's hurt immunity. */
    public static final int[] BEAM_PULSES = {BEAM_ACTIVE_START, BEAM_ACTIVE_START + 10, BEAM_ACTIVE_START + 20};
    public static final double BEAM_RANGE = 36;
    public static final double BEAM_RADIUS = .75;
    /** Degrees per tick the body may follow the target while the beam is prepared. */
    public static final float BEAM_TRACK_SPEED = 5;

    // --- Corte do Édito (blade) ---
    public static final int BLADE_LOCK = GevrielAction.BLADE.lock;
    public static final int BLADE_RELEASE_CUE = GevrielTempo.at(36);
    public static final int BLADE_LAUNCH = GevrielTempo.at(44);
    public static final double BLADE_SPEED = 1.25 * GevrielTempo.TEMPO;
    public static final double BLADE_RANGE = 32;
    public static final double BLADE_HEIGHT = 2.6;
    public static final double BLADE_HALF_WIDTH = .35;
    public static final int BLADE_MAX_HITS = 3;
    public static final int BLADE_SCAR_TICKS = 12;
    /** Half length of the warning line drawn on the floor across the locked target position. */
    public static final double BLADE_WARN_HALF = 3.5;
    /** The blade leaves the floor in front of the body, not from inside it. */
    public static final double BLADE_LEAD = 1.2;
    public static final float BLADE_TRACK_SPEED = 6;

    // --- Selo do Mensageiro (palm) ---
    public static final int PALM_LOCK = GevrielAction.PALM.lock;
    public static final int PALM_HIT_FROM = GevrielTempo.at(15), PALM_HIT_TO = GevrielTempo.at(17);
    public static final double PALM_REACH = 3;
    public static final double PALM_CONE_DEGREES = 65;
    public static final float PALM_TRACK_SPEED = 12;
    public static final double PALM_KNOCKBACK = .6;

    // --- Descida do Juízo (descent) ---
    public static final int DESCENT_MARK = GevrielAction.DESCENT.lock;
    public static final int DESCENT_IMPACT_FROM = GevrielTempo.at(21), DESCENT_IMPACT_TO = GevrielTempo.at(23);
    public static final double DESCENT_RADIUS = 1.8;
    public static final double DESCENT_LIFT_PER_TICK = .09 * GevrielTempo.TEMPO;
    /** How close to the mark the body must be on impact; farther means the descent was blocked and deals nothing. */
    public static final double DESCENT_ARRIVAL = 1.6;

    // --- Passo oblíquo (step) ---
    public static final int STEP_MOVE_FROM = GevrielTempo.at(4), STEP_MOVE_TO = GevrielTempo.at(19);
    public static final double STEP_DISTANCE = 3;

    // --- phases ---
    public static final float PHASE_TWO_HEALTH = .5f;
    public static final int MANIFESTATION_TICKS = GevrielMotion.INTRO_TICKS;

    // --- positioning (blocks, centre to centre) ---
    /** The band he keeps between actions: farther in the first phase, a little closer in the second. */
    public static final double PHASE_ONE_NEAR = 9, PHASE_ONE_FAR = 15, PHASE_TWO_NEAR = 8, PHASE_TWO_FAR = 13;
    /** Closer than this he sinks to {@link #HOVER_CLOSE} and fights where he is. */
    public static final double PRESSED = 7;
    /** Flight height above the target's feet (the hitbox's feet; the model levitates a little higher still). */
    public static final double HOVER = 3, HOVER_CLOSE = 1.2;

    /** Against creatures other than players: the light of a Circle II angel cuts through common mobs. */
    public static final float MOB_DAMAGE_MULTIPLIER = 3, BOSS_DAMAGE_MULTIPLIER = 1.5f;
    public static final double APPROACH_SPEED = 1.0, STRAFE_SPEED = .75, RETREAT_SPEED = .9;

    /** Model pixels to blocks at the rendered scale. */
    public static final double PIXEL = GevrielMotion.SCALE / 16.0;
    /**
     * The left palm at the peak of {@code cast_release}, in model pixels: left, up from the feet (the levitation included),
     * forward. Measured from the rig, so the server's physical origin matches the drawn hand.
     */
    public static final double PALM_LEFT = 7.5, PALM_UP = 31.5, PALM_FORWARD = 12;

    /** The beam's physical origin for a body at {@code feet} facing {@code yawDegrees}. Server and client agree on it. */
    public static Vec3 palmOrigin(Vec3 feet, float yawDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // facing
        double lx = Math.cos(yaw), lz = Math.sin(yaw);  // the body's own left
        return feet.add((fx * PALM_FORWARD + lx * PALM_LEFT) * PIXEL, PALM_UP * PIXEL, (fz * PALM_FORWARD + lz * PALM_LEFT) * PIXEL);
    }

    /** Ticks after its launch for the blade front to cross {@code distance}. */
    public static double bladeTicksTo(double distance) {
        return distance / BLADE_SPEED;
    }

    /** The blade front's distance at {@code elapsed} ticks into the action, before any stop. */
    public static double bladeFront(double elapsed) {
        return Math.clamp((elapsed - BLADE_LAUNCH) * BLADE_SPEED, 0, BLADE_RANGE);
    }
}
