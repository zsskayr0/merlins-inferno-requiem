package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;

/**
 * Which of the 87 clips the body plays, sampled once a client tick from what the server syncs. Never used by movement,
 * combat or networking. Three layers, the first that applies wins: death; an action the server named (a blow, a
 * reaction, a call, a step of the submission); and its movement, where this class finds the passages by itself (setting
 * off, pulling up, diving, surfacing, hauling out) and otherwise the loop that fits its medium, pace, turn and mood.
 */
public final class KrandalMotion {
    /** One tick of what is synced. {@code heat} is standing on or beside lava; {@code seed} varies the idles per animal. */
    public record Frame(Medium medium, double pace, double lift, float turned, double climb, KrandalMood mood,
                        boolean dead, int action, boolean heat, int seed, boolean bed) {
        public Frame(Medium medium, double pace, double lift, float turned, double climb, KrandalMood mood,
                     boolean dead, int action, boolean heat, int seed) {
            this(medium, pace, lift, turned, climb, mood, dead, action, heat, seed, false);
        }
        /** Walking the bed of the lava is walking: the land gaits, idles and ways of lying, with no climb to read. */
        Frame footed() { return bed && medium.lava() ? new Frame(Medium.LAND, pace, 0, turned, 0, mood, dead, action, heat, seed, true) : this; }
    }

    private enum Band { STILL, SLOW, CRUISE, FAST }

    private KrandalClip clip = IDLE, previous = IDLE;
    private int serial, left, blend = 4, lastAction, idleFor, idleCount, easing, sinking, rising;
    private boolean passage, dead, started, bed;
    private Medium medium = Medium.LAND, footing = Medium.LAND;
    private Band band = Band.STILL;
    private double rate = 1, lastPace, climb;

    public KrandalClip clip() { return clip; }
    /** Changes whenever the same clip has to start over. */
    public int serial() { return serial; }
    public double rate() { return rate; }
    /**
     * Ticks to blend into the clip now playing. None at all out of a full turn: the spin ends 360 degrees and the roll
     * 720 from where it began, which is the same pose, and blending those numbers down would unwind them on screen.
     */
    public int blend() { return fullTurn(previous) ? 0 : blend; }
    public static boolean fullTurn(KrandalClip clip) {
        return clip == TAIL_SPIN || clip == DEATH_ROLL_LEFT || clip == DEATH_ROLL_RIGHT;
    }
    public boolean acting() { return left > 0 && !passage; }

    public void tick(Frame seen) {
        if (dead) return;
        Frame f = seen.footed();
        // Settling onto the bed or lifting off it is no hauling out or in: the loops meet as they are.
        boolean settled = f.bed() != bed;
        bed = f.bed();
        if (settled && started) footing = f.medium() == Medium.AIR ? footing : f.medium();
        if (f.dead()) {
            dead = true;
            set(medium.lava() || seen.medium().lava() ? DEATH_DEEP : DEATH_LAND, 3, false, 0);
            return;
        }
        climb += .3 * (f.climb() - climb);
        Band now = band(f.medium(), f.pace());
        if (settled) band = now;
        if (!started) {
            // First sight of it: straight into its loop, no passage it was never seen to begin.
            started = true;
            medium = f.medium();
            footing = medium == Medium.AIR ? Medium.LAND : medium;
            band = now;
            lastAction = f.action();
            lastPace = f.pace();
        }
        if (f.action() != lastAction) {
            lastAction = f.action();
            KrandalClip named = f.action() == 0 ? null : KrandalClip.of((f.action() & 0xff) - 1);
            if (named != null) set(named, named.group == Group.COMBAT ? 2 : 4, false, named.ticks);
            else if (!passage) left = 0;
        }
        KrandalClip crossing = left > 0 && !passage ? null : passage(f, now);
        if (crossing != null) set(crossing, 4, true, crossing.ticks);
        else if (left > 0 && --left > 0) {
            // A passage is dropped as soon as what it led to is gone; an action plays out.
            if (!passage || holds(f, now)) {
                remember(f, now);
                return;
            }
            left = 0;
        }
        if (left == 0) {
            KrandalClip loop = loop(f, now);
            if (loop != clip) set(loop, f.medium().lava() ? 5 : loop.stride != 0 && clip.stride != 0 ? 4 : 7, false, 0);
            rate = rate(loop, Math.abs(f.pace()));
        }
        remember(f, now);
    }

    private void remember(Frame f, Band now) {
        medium = f.medium();
        if (medium != Medium.AIR) footing = medium;
        band = now;
        lastPace = f.pace();
    }

    private void set(KrandalClip next, int blendTicks, boolean isPassage, int ticks) {
        previous = clip;
        if (next == clip) serial++;
        clip = next;
        blend = blendTicks;
        passage = isPassage;
        left = ticks;
        rate = 1;
        if (next.group != Group.LAND || next.stride != 0) idleFor = 0;
    }

    private static Band band(Medium medium, double pace) {
        double p = Math.abs(pace);
        if (medium != Medium.SURFACE && medium != Medium.DEEP) return p < .012 ? Band.STILL : p < .05 ? Band.SLOW : p < .14 ? Band.CRUISE : Band.FAST;
        return p < .02 ? Band.STILL : p < .4 ? Band.SLOW : p < 1.15 ? Band.CRUISE : Band.FAST;
    }

    /** The clip that carries it over a change of medium, depth or pace, or null. */
    private KrandalClip passage(Frame f, Band now) {
        Medium to = f.medium();
        // A moment off the ground or out of the lava is not a crossing: what counts is where it last was.
        if (to == Medium.AIR) return null;
        // Back into the lava out of a leap is no crossing either: it left swimming and comes back swimming.
        if (medium == Medium.AIR && footing.lava() && to.lava()) return null;
        // At a swimmer's pace the body itself shows the line it is on; the set pieces of diving, surfacing and tipping
        // over only belong to an animal going slowly, and held a fast one stiff.
        boolean slow = now.ordinal() <= Band.SLOW.ordinal();
        if (to != footing) {
            if (footing == Medium.LAND && to.lava()) return BANK_IN;
            if (footing.lava() && to == Medium.LAND) return BANK_OUT;
            if (footing == Medium.SURFACE && to == Medium.DEEP) return !slow ? null : now == Band.STILL ? SOUND : DIVE;
            if (footing == Medium.DEEP && to == Medium.SURFACE) return !slow ? null : now == Band.STILL ? SURFACE : ASCEND;
            return null;
        }
        if (medium == Medium.AIR) return null;
        if (to == Medium.DEEP) {
            // A change of level under the surface: the body tips before it settles into the climb or the descent.
            boolean down = f.lift() < -.12, up = f.lift() > .12;
            sinking = down ? sinking + 1 : 0;
            rising = up ? rising + 1 : 0;
            if (slow && sinking == 1 && clip != DIVE && clip != SOUND) return LEVEL_DOWN;
            if (slow && rising == 1) return LEVEL_UP;
        } else sinking = rising = 0;
        if (now == band) {
            if (to.lava() && now.ordinal() >= Band.CRUISE.ordinal()) {
                double drop = lastPace - f.pace();
                // Hauled up short, or let go to glide on what it has.
                if (drop > .03 && clip != WATER_BRAKE) return WATER_BRAKE;
                easing = drop > .001 && drop < .02 ? easing + 1 : 0;
                if (easing == 6) return GLIDE_START;
            }
            return null;
        }
        easing = 0;
        boolean faster = now.ordinal() > band.ordinal();
        if (to == Medium.LAND) {
            if (f.pace() < 0) return null;
            if (band == Band.STILL) return now == Band.FAST ? ACCELERATE : WALK_START;
            if (now == Band.STILL) return band == Band.FAST ? DECELERATE : WALK_STOP;
            if (now == Band.FAST) return ACCELERATE;
            return band == Band.FAST ? DECELERATE : null;
        }
        if (to.lava()) {
            if (band == Band.STILL && now.ordinal() >= Band.CRUISE.ordinal()) return PUSH_OFF;
            if (faster && now == Band.FAST) return SWIM_ACCELERATE;
            if (!faster && band == Band.FAST) return SWIM_DECELERATE;
        }
        return null;
    }

    /** Whether the passage under way still leads where it is going. */
    private boolean holds(Frame f, Band now) {
        return switch (clip) {
            case WALK_START, ACCELERATE -> f.medium() == Medium.LAND && now != Band.STILL;
            case WALK_STOP -> f.medium() == Medium.LAND && now == Band.STILL;
            case DECELERATE -> f.medium() == Medium.LAND && now != Band.FAST;
            case PUSH_OFF, SWIM_ACCELERATE -> f.medium().lava() && now.ordinal() >= Band.CRUISE.ordinal();
            case SWIM_DECELERATE, GLIDE_START, WATER_BRAKE -> f.medium().lava() && now != Band.FAST;
            case BANK_IN, DIVE, SOUND, ASCEND, SURFACE, LEVEL_DOWN, LEVEL_UP -> f.medium().lava();
            case BANK_OUT -> !f.medium().lava();
            default -> true;
        };
    }

    private KrandalClip loop(Frame f, Band now) {
        float turn = f.turned();
        if (f.medium() == Medium.LAND) {
            if (f.pace() < -.012) return BACKPEDAL;
            if (now == Band.STILL) {
                if (Math.abs(turn) > 1) return turn < 0 ? TURN_LEFT : TURN_RIGHT;
                return standing(f);
            }
            if (climb > .05) return STEP_UP;
            if (climb < -.05) return STEP_DOWN;
            if (now != Band.FAST && Math.abs(turn) > 2.5) return turn < 0 ? TURN_LEFT : TURN_RIGHT;
            return now == Band.SLOW ? WALK_SLOW : now == Band.CRUISE ? WALK : SPRINT;
        }
        if (f.medium() == Medium.AIR) {
            // Off the ground it keeps the loop it had, but never one that tips the body: that pose would stay tipped.
            boolean tipped = clip == SWIM_UP || clip == SWIM_DOWN;
            return clip.loops() && clip.group != Group.BEHAVIOUR && !tipped ? clip : footing.lava() ? SWIM : WALK;
        }
        if (f.mood() == KrandalMood.SUBMIT && now == Band.STILL) return SUBMIT;
        if (f.medium() == Medium.DEEP && Math.abs(f.lift()) > .12 && Math.abs(f.lift()) > Math.abs(f.pace()) * .45)
            return f.lift() > 0 ? SWIM_UP : SWIM_DOWN;
        if (now == Band.STILL) return f.medium() == Medium.SURFACE ? SURFACE_IDLE : SUBMERGED_IDLE;
        if (now.ordinal() >= Band.CRUISE.ordinal()) {
            if (Math.abs(turn) > 8) return turn < 0 ? CARVE_LEFT : CARVE_RIGHT;
            if (Math.abs(turn) > 3) return turn < 0 ? BANK_LEFT : BANK_RIGHT;
        }
        return now == Band.SLOW ? SWIM_SLOW : now == Band.CRUISE ? SWIM : SWIM_FAST;
    }

    /** Standing on land: what its mood has it do, and when it has none, the watch with its small habits. */
    private KrandalClip standing(Frame f) {
        if (f.mood() != KrandalMood.NEUTRAL) return f.mood().loop;
        boolean idle = clip == IDLE || clip == IDLE_SCENT || clip == IDLE_HEAT || clip == IDLE_TWITCH;
        if (!idle) {
            idleFor = 0;
            return IDLE;
        }
        if (++idleFor < clip.ticks) return clip;
        idleFor = 0;
        // After each cycle: mostly the watch, now and then a habit. Heat brings the open mouth.
        int roll = Math.floorMod(f.seed() * 31 + ++idleCount * 17, 10);
        if (clip != IDLE) return IDLE;
        return roll < 5 ? IDLE : roll < 7 ? (f.heat() ? IDLE_HEAT : IDLE_SCENT) : roll < 8 ? IDLE_SCENT : roll < 9 ? IDLE_TWITCH
                : f.heat() ? IDLE_HEAT : IDLE;
    }

    /** A gait plays as fast as the ground goes by under it, within what still reads as the same gait. */
    private static double rate(KrandalClip loop, double pace) {
        double natural = Math.abs(loop.pace());
        if (natural > 0) return Math.max(.5, Math.min(2.2, pace / natural));
        return switch (loop) {
            case SWIM_SLOW -> Math.max(.6, Math.min(1.4, pace / KrandalTuning.SWIM_SLOW));
            case SWIM, BANK_LEFT, BANK_RIGHT -> Math.max(.7, Math.min(1.35, pace / KrandalTuning.SWIM));
            case SWIM_FAST, CARVE_LEFT, CARVE_RIGHT -> Math.max(.8, Math.min(1.45, pace / KrandalTuning.SWIM_FAST));
            default -> 1;
        };
    }
}
