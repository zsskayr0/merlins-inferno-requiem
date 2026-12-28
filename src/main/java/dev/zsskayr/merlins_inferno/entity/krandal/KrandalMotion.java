package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;

/**
 * Which of its clips the body plays, sampled once a client tick from what the server syncs. Never used by movement,
 * combat or networking. Four layers, the first that applies wins: death; its life given out, on land or in the lava; an action the server named (a blow, a
 * reaction, a call, a step of the submission); and its movement, where this class finds the passages by itself (setting
 * off, pulling up, diving, surfacing, hauling out) and otherwise the loop that fits its medium, pace, turn and mood.
 * A young one is asked for the same things and does them its own way: see {@link #own}.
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
    /** Days old, grown until told; blocks it goes at the pace of its size, and blocks a stride of its legs is long, the drawn model's being 1. */
    private double days = 260, going = 1, legs = 1;
    private int running, clipAge, shownSerial, wink = -1, nextWink = 40;
    private KrandalClip shown;
    private float previousLift, lift, previousSpin, spin;
    /** Its right eye and its left one. */
    private final float[] previousShut = new float[2], shut = new float[2];
    private KrandalClip led;
    private boolean rightShut, leftShut;
    private final java.util.Random random = new java.util.Random();

    /** How old and how large it is: what it does in its own way, and how far a stride of it goes. */
    public void age(double days, boolean female, double scale) {
        this.days = days;
        going = KrandalAge.pace(scale);
        legs = scale * KrandalAge.stride(days, female);
    }
    // Where one way of doing a thing gives way to the next.
    public static final double HATCHLING = 11.8, SETTLED = 16, JUVENILE = 34.4;
    private static final double SWIMS_AS_TADPOLE = 6.5, LIES_AS_TADPOLE = 7.4, SMALL = 15, YOUNG = 30;
    private boolean tad() { return KrandalAge.tadpole(days); }

    /** The clip a young one has for what a grown one does with this; the same one when it does it as they do. */
    private KrandalClip own(KrandalClip grown) {
        if (days >= JUVENILE) return grown;
        boolean hatch = days < HATCHLING;
        return switch (grown) {
            case WALK_SLOW, WALK, SPRINT, BACKPEDAL, STEP_UP, STEP_DOWN -> tad() ? TAD_SWIM : grown == BACKPEDAL ? grown : hatch ? HATCH_WALK : JUV_WALK;
            case SWIM_SLOW, SWIM, SWIM_FAST, BANK_LEFT, BANK_RIGHT, CARVE_LEFT, CARVE_RIGHT, SWIM_UP, SWIM_DOWN ->
                    tad() && grown == SWIM_FAST ? TAD_DART : days < SWIMS_AS_TADPOLE ? TAD_SWIM : hatch ? HATCH_SWIM : JUV_SWIM;
            case TURN_LEFT, TURN_RIGHT -> tad() ? TAD_SWIM : grown;
            case IDLE, IDLE_SCENT, IDLE_HEAT, IDLE_TWITCH, TAMED_IDLE -> days < LIES_AS_TADPOLE ? TAD_IDLE : days < SETTLED ? HATCH_IDLE : grown;
            case SURFACE_IDLE, SUBMERGED_IDLE -> days < LIES_AS_TADPOLE ? TAD_IDLE : grown;
            case BELLY_REST, REST_WATCH -> days < LIES_AS_TADPOLE ? TAD_SLEEP : days < SETTLED ? HATCH_SLEEP : grown;
            case ROAR, GROWL -> tad() ? TAD_CALL : days < SMALL ? HATCH_SQUEAK : days < YOUNG ? JUV_ROAR : grown;
            case SURVEY, TRACK -> tad() ? TAD_LOOK : days < SMALL ? HATCH_LOOK : days < YOUNG ? JUV_LOOK : grown;
            case DEATH_ROLL_LEFT, DEATH_ROLL_RIGHT -> tad() ? HATCH_ROLL : days < YOUNG ? JUV_ROLL : grown;
            default -> grown;
        };
    }
    /** Between the walk and the run of a young one: whichever is nearer its own pace. */
    private KrandalClip young(KrandalClip loop, double pace) {
        if (loop != HATCH_WALK && loop != JUV_WALK) return loop;
        KrandalClip run = loop == HATCH_WALK ? HATCH_RUN : JUV_RUN;
        return pace * going / legs > Math.sqrt(loop.pace() * run.pace()) * (clip == run ? .9 : 1.3) ? run : loop;
    }
    /** What a young one gets up to by itself between one while and the next, or null. */
    private KrandalClip whim(boolean lava) {
        if (days >= YOUNG || lava && !tad() || random.nextInt(3) == 0) return null;
        int roll = random.nextInt(10);
        return roll < 4 ? own(SURVEY) : roll < 7 ? tad() ? TAD_PLAY : HATCH_PLAY : roll < 9 ? own(ROAR) : tad() ? TAD_CHASE : HATCH_CHASE;
    }

    /** Ticks from being saved to being itself again. */
    public static final int RISES = HAUL_UP.ticks;
    private boolean down, fell, carries;
    private float previousOver = 1, over = 1;
    /** Whether it lies with its life given out, and whether somebody is on its back as it does. */
    public void fallen(boolean down, boolean carries) {
        this.down = down;
        this.carries = carries;
    }
    /** How much of the way over onto its back it goes in the lava: little of it with somebody up there. Drawing only. */
    public float over(float partial) { return clip == FOUNDER || clip == ADRIFT || clip == RIGHT_ITSELF ? previousOver + partial * (over - previousOver) : 1; }
    /** It lies belly up, or is on its way there or back. */
    public boolean turnsOver() { return clip.group == Group.FALLEN; }
    /** It gives way where it is, lies there, and is moved from one way of lying to the other as the lava leaves it on the bank or takes it. Saved, it gets up. */
    private boolean lies(Frame seen) {
        boolean lava = seen.medium() == Medium.AIR ? footing.lava() : seen.medium().lava();
        if (!down) {
            if (fell) set(lava ? RIGHT_ITSELF : HAUL_UP, 4, false, RISES);
            fell = false;
            return false;
        }
        KrandalClip lying = lava ? ADRIFT : LIE_FALLEN;
        if (!fell) {
            fell = true;
            if (started) set(lava ? FOUNDER : COLLAPSE, 3, false, (lava ? FOUNDER : COLLAPSE).ticks);
            else set(lying, 0, false, 0); // first seen when it lay there already
        } else if (left > 0) left--;
        else if (clip != lying) set(lying, clip == FOUNDER && lava || clip == COLLAPSE && !lava ? 1 : 16, false, 0);
        started = true;
        lastAction = seen.action();
        return true;
    }

    /** 0 on the ground, 1 where nothing holds its feet: what the body of another age is stood on. Drawing only. */
    public float lift(float partial) { return previousLift + partial * (lift - previousLift); }
    /** Degrees the whole of it has gone round after its own tail. Drawing only. */
    public float spin(float partial) { return previousSpin + partial * (spin - previousSpin); }
    /** How far its right eye or its left one is shut, 0 to 1. Drawing only. */
    public float shut(float partial, boolean right) {
        int i = right ? 0 : 1;
        return previousShut[i] + partial * (shut[i] - previousShut[i]);
    }
    /** What a scene has it do, and which of its eyes are shut in it; null once it is let go. */
    public void led(KrandalClip clip, boolean rightShut, boolean leftShut) {
        led = clip;
        this.rightShut = rightShut;
        this.leftShut = leftShut;
    }

    /** What goes with the clip under way and is not in it. */
    private void carry(Frame f) {
        if (clip != shown || serial != shownSerial) {
            shown = clip;
            shownSerial = serial;
            clipAge = -blend();
        } else clipAge++;
        previousLift = lift;
        lift += .3F * ((f.medium() == Medium.LAND ? 0 : 1) - lift);
        if (Math.abs(lift - Math.round(lift)) < .01F) lift = Math.round(lift);
        previousOver = over;
        over += .12F * ((carries ? .12F : 1) - over);
        previousSpin = spin;
        float turn = clip == HATCH_CHASE ? -360 : clip == TAD_CHASE ? -720 : 0;
        if (turn != 0) spin = turn * Math.clamp(clipAge / (float) clip.ticks, 0, 1);
        else if (spin != 0) {
            // Done, it faces as it did. Called away half round, it swings on to there the short way.
            float left = (float) Math.IEEEremainder(spin, 360);
            previousSpin = left;
            spin = Math.abs(left) < 1 ? 0 : left * .6F;
        }
        float both = led != null ? 0 : lids(shut[0]);
        for (int i = 0; i < 2; i++) {
            previousShut[i] = shut[i];
            shut[i] = led == null ? both : shut[i] + .3F * (((i == 0 ? rightShut : leftShut) ? 1 : 0) - shut[i]);
        }
    }
    /** How far they are shut when nothing shuts one of them alone; {@code was}: a tick ago. */
    private float lids(float was) {
        // Fallen, they hang half shut, and close now and then; dead there, they close.
        if (fell) return was + .12F * ((dead || clipAge % 90 > 66 ? 1 : .55F) - was);
        if (days >= YOUNG) return was < .05F ? 0 : was * .7F;
        if (clip == HATCH_SLEEP || clip == TAD_SLEEP) return was + .25F * (1 - was);
        if (wink < 0 && --nextWink <= 0) wink = 0;
        float now = wink < 0 ? Math.max(0, was - .5F) : wink == 0 ? .6F : wink < 3 ? 1 : .4F;
        if (wink >= 0 && ++wink > 3) {
            wink = -1;
            nextWink = 40 + random.nextInt(60);
        }
        return now;
    }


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
        return clip == TAIL_SPIN || clip == DEATH_ROLL_LEFT || clip == DEATH_ROLL_RIGHT || clip == JUV_ROLL;
    }
    public boolean acting() { return left > 0 && !passage; }

    public void tick(Frame seen) {
        Frame f = seen.footed();
        if (led != null && !f.dead()) follow(f);
        else settle(seen, f);
        carry(f);
    }
    /** At the clip a scene has it in, its feet as fast as the ground goes by. */
    private void follow(Frame f) {
        if (clip != led) set(led, 5, false, 0);
        left = 0;
        passage = false;
        double pace = Math.abs(f.pace()) / going;
        rate = rate(led, pace);
        lastAction = f.action();
        started = true;
        remember(f, band(f.medium(), pace));
    }
    private void settle(Frame seen, Frame f) {
        if (dead) return;
        // Settling onto the bed or lifting off it is no hauling out or in: the loops meet as they are.
        boolean settled = f.bed() != bed;
        bed = f.bed();
        if (settled && started) footing = f.medium() == Medium.AIR ? footing : f.medium();
        if (f.dead()) {
            dead = true;
            if (fell) {
                // Nobody came. It is down already: only its breath stops.
                rate = 0;
                return;
            }
            set(medium.lava() || seen.medium().lava() ? DEATH_DEEP : DEATH_LAND, 3, false, 0);
            return;
        }
        if (lies(seen)) {
            remember(f, Band.STILL);
            return;
        }
        climb += .3 * (f.climb() - climb);
        // Fast or slow for its size.
        double pace = f.pace() / going;
        Band now = band(f.medium(), pace);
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
            if (named != null) set(own(named), named.group == Group.COMBAT ? 2 : 4, false, own(named).ticks);
            // A young one's lasts as long as it lasts, whatever the grown one's would have.
            else if (!passage && clip.group != Group.YOUNG) left = 0;
        }
        KrandalClip crossing = left > 0 && !passage ? null : passage(f, now);
        // The passages from one gait to the next are a grown animal's; a tadpole has none at all.
        if (days < JUVENILE && crossing != null && (crossing.group != Group.CROSSING || days < HATCHLING)) crossing = null;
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
            KrandalClip loop = days < JUVENILE ? youth(f, now, pace) : loop(f, now);
            if (left > 0) {
                remember(f, now);
                return;
            }
            if (loop != clip) set(loop, f.medium().lava() ? 5 : loop.stride != 0 && clip.stride != 0 ? 4 : 7, false, 0);
            rate = rate(loop, Math.abs(pace));
        }
        running = clip == HATCH_RUN ? running + 1 : 0;
        remember(f, now);
    }

    /** A young one's loop, or, with {@link #left} set, something it does once: a whim, what comes of one, a fall. */
    private KrandalClip youth(Frame f, Band now, double pace) {
        boolean still = now == Band.STILL && Math.abs(f.turned()) <= 1, calm = f.mood() == KrandalMood.NEUTRAL || f.mood() == KrandalMood.TAMED;
        if (still && (clip == TAD_CHASE || clip == HATCH_CHASE)) {
            once(clip == TAD_CHASE ? TAD_DIZZY : HATCH_DIZZY, 3);
            return clip;
        }
        if (now == Band.STILL && running > 14 && days < SMALL && f.medium() == Medium.LAND && random.nextInt(3) == 0) {
            once(HATCH_TRIP, 1);
            return clip;
        }
        KrandalClip grown = loop(f, now), loop = young(own(grown), Math.abs(pace));
        boolean waiting = loop == TAD_IDLE || loop == HATCH_IDLE || loop == IDLE || loop == IDLE_SCENT || loop == IDLE_HEAT || loop == IDLE_TWITCH || loop == TAMED_IDLE;
        if (!still || !calm || !waiting || clip != loop) {
            whims = 0;
            return loop;
        }
        if (++whims < 60 || whims % 40 != 0) return loop;
        KrandalClip whim = whim(f.medium().lava());
        if (whim == null) return loop;
        whims = 0;
        once(whim, 5);
        return clip;
    }
    private int whims;
    private void once(KrandalClip what, int blendTicks) {
        set(what, blendTicks, false, what.ticks + blendTicks);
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
        return p < .02 ? Band.STILL : p < .55 ? Band.SLOW : p < 1.55 ? Band.CRUISE : Band.FAST;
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
                if (drop > .042 && clip != WATER_BRAKE) return WATER_BRAKE;
                easing = drop > .0014 && drop < .028 ? easing + 1 : 0;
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
    private double rate(KrandalClip loop, double pace) {
        double natural = Math.abs(loop.pace());
        // On its feet a stride is as long as its legs are; in the lava a small one's tail only beats the faster for going faster than it does.
        if (loop == TAD_SWIM || loop == HATCH_SWIM || loop == JUV_SWIM) return Math.clamp(pace / KrandalTuning.SWIM, .7, 1.6);
        if (loop == TAD_DART) return Math.clamp(pace / KrandalTuning.SWIM_FAST, .8, 1.45);
        if (natural > 0) return Math.max(.5, Math.min(2.2, pace * going / (natural * legs)));
        return switch (loop) {
            case SWIM_SLOW -> Math.max(.6, Math.min(1.4, pace / KrandalTuning.SWIM_SLOW));
            case SWIM, BANK_LEFT, BANK_RIGHT -> Math.max(.7, Math.min(1.35, pace / KrandalTuning.SWIM));
            case SWIM_FAST, CARVE_LEFT, CARVE_RIGHT -> Math.max(.8, Math.min(1.45, pace / KrandalTuning.SWIM_FAST));
            default -> 1;
        };
    }
}
