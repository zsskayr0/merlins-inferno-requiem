package dev.zsskayr.merlins_inferno.entity.courser;

import static dev.zsskayr.merlins_inferno.entity.courser.CourserClip.*;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Which of its clips the body plays, sampled once a client tick from what the server tells. It is always in one of a few ways of being held:
 * upright, on all fours at a run, on all fours for want of breath, with its head down, lying, asleep, off the ground or in the water. From one to the
 * next it takes the clip that leads there, and stays with the loop that fits. The young have fewer of either, and what they get up to by themselves.
 */
public final class CourserMotion {
    /** One tick of what is known of it. {@code pace}: blocks a tick, under 0 going back; {@code turned}: degrees it came round by. */
    public record Frame(double pace, float turned, boolean grounded, boolean swims, double fallen, CourserMood mood, boolean tired, boolean loaded, boolean dead, boolean down, int action) {}
    private enum Hold { UP, RUN, WEARY, GRAZE, DRINK, LIE, SLEEP, AIR, SWIM, WAIT }

    /** Ticks from being saved to being on its feet. */
    public static final int RISES = WAKE.ticks() + SIT_RISE.ticks();

    private CourserClip clip = IDLE, led;
    private Hold hold = Hold.UP;
    private final ArrayDeque<CourserClip> next = new ArrayDeque<>();
    private int serial, left, blend = 4, lastAction, still, idles, running, set, wink;
    private double rate = 1, scale = 1, days = 40, rode;
    private boolean started, dead, down, act;
    private final Random random = new Random();

    public void age(double days, boolean female, double scale) {
        this.days = days;
        this.scale = scale;
        int now = CourserClip.set(days, female);
        if (now != set) {
            set = now;
            next.clear();
            left = 0;
            if (!clip.has(set)) clip = IDLE;
        }
    }
    public CourserClip clip() { return clip; }
    public int set() { return set; }
    /** Changes whenever the same clip has to start over. */
    public int serial() { return serial; }
    public double rate() { return rate; }
    public int blend() { return blend; }
    /** What a scene has it do; null once it is let go. */
    public void led(CourserClip clip) { led = clip; }
    /** A scene has it, and says itself what is heard of it. */
    public boolean inScene() { return led != null; }
    /** It is on all fours. */
    public boolean four() { return hold == Hold.RUN || hold == Hold.WEARY; }

    private CourserClip own(CourserClip grown) {
        if (grown.has(set)) return grown;
        return switch (grown) {
            case TROT, SPRINT -> RUN;
            case WALK_LOADED, WALK_TIRED -> WALK;
            case SIT, TIRED -> LIE;
            case SIT_DOWN -> LIE_DOWN;
            case SIT_RISE -> GET_UP;
            case LAND_HEAVY -> LAND;
            case THREAT, BUCK, REFUSE, ANTLER_BOW -> HEAD_TOSS;
            default -> IDLE;
        };
    }
    private boolean young() { return set > 1; }

    public void tick(Frame f) {
        if (led != null && !f.dead) {
            if (clip != led) set(led, 6, 0);
            next.clear();
            hold = Hold.UP;
            rate = rate(led, f.pace);
            started = true;
            lastAction = f.action;
            left = 0;
            return;
        }
        settle(f);
    }
    private void settle(Frame f) {
        if (dead) return;
        if (f.dead || f.down) {
            if (!down) set(DEATH, started ? 4 : 0, 0);
            rate = 1;
            down = true;
            dead = f.dead;
            started = true;
            lastAction = f.action;
            return;
        }
        if (down) {
            // saved: it comes to, and gets up
            down = false;
            next.clear();
            next.add(own(SIT_RISE));
            set(WAKE, 14, WAKE.ticks(set));
            hold = Hold.UP;
        }
        Hold to = hold(f);
        if (!started) {
            started = true;
            hold = to;
            lastAction = f.action;
        }
        if (f.action != lastAction) {
            lastAction = f.action;
            CourserClip named = f.action == 0 ? null : CourserClip.of((f.action & 0xff) - 1);
            if (named != null) {
                named = own(named);
                next.clear();
                set(named, named == HURT_LEFT || named == HURT_RIGHT || named == HURT_HEAVY ? 2 : 4, named.ticks(set));
                act = true;
                hold = Hold.UP;
            } else if (act) left = 0;
        }
        if (to != hold && !(act && left > 0)) {
            passes(f, to);
            hold = to;
        }
        if (left > 0 && --left > 0) {
            boolean moves = Math.abs(f.pace) > .03;
            // whatever it did by itself where it stood is over as soon as it goes
            if (act || next.contains(clip) || !idle(clip) || !moves) {
                if (clip == GO_DOWN || clip == RISE_UP) rate = 1;
                return;
            }
        }
        if (!next.isEmpty()) {
            CourserClip then = next.poll();
            set(then, 1, then.ticks(set));
            return;
        }
        act = false;
        left = 0;
        CourserClip loop = loop(f);
        if (left > 0) return;
        if (loop != clip) set(loop, clip.loops && loop.loops ? 5 : 2, 0);
        rate = rate(loop, f.pace);
    }

    private Hold hold(Frame f) {
        double pace = Math.abs(f.pace), own = CourserAge.pace(scale);
        if (f.swims) return Hold.SWIM;
        if (!f.grounded) return Hold.AIR;
        if (pace > (hold == Hold.RUN || hold == Hold.AIR && rode > 0 ? CourserTuning.UP_AT : CourserTuning.DOWN_AT) * own && f.pace > 0) return Hold.RUN;
        if (pace < .012) switch (f.mood) {
            case GRAZE: return Hold.GRAZE;
            case DRINK: return Hold.DRINK;
            case SIT: return Hold.LIE;
            case SLEEP: return Hold.SLEEP;
            case WAIT: return Hold.WAIT;
            default:
        }
        return f.tired && !young() ? Hold.WEARY : Hold.UP;
    }

    /** The clips that lead from the way it is held to the other. */
    private void passes(Frame f, Hold to) {
        next.clear();
        left = 0;
        Hold from = hold;
        boolean fast = Math.abs(f.pace) > .05;
        if (from == Hold.RUN) rode = f.pace;
        switch (from) {
            case LIE, SLEEP -> {
                if (from == Hold.SLEEP) next.add(WAKE);
                if (to != Hold.LIE && to != Hold.SLEEP) next.add(own(SIT_RISE));
            }
            case GRAZE, DRINK -> { if (to != Hold.GRAZE && to != Hold.DRINK) next.add(GRAZE_UP); }
            case WEARY -> { if (to == Hold.UP && !fast) next.add(TIRED_UP); }
            case WAIT -> next.add(MOUNT_RISE);
            case AIR -> {
                if (to == Hold.RUN) next.add(RUN_LAND.has(set) ? RUN_LAND : LAND);
                else if (to != Hold.SWIM && !fast) next.add(own(f.fallen > 5 ? LAND_HEAVY : LAND));
            }
            case RUN -> {
                if (to == Hold.UP || to == Hold.WEARY && fast) next.add(fast ? RISE_UP : BRAKE);
                else if (to == Hold.WEARY) next.add(STOP_TIRED);
            }
            default -> {}
        }
        switch (to) {
            case LIE, SLEEP -> {
                if (from != Hold.LIE && from != Hold.SLEEP) next.add(own(SIT_DOWN));
                if (to == Hold.SLEEP) next.add(FALL_ASLEEP);
            }
            case GRAZE, DRINK -> { if (from != Hold.GRAZE && from != Hold.DRINK) next.add(GRAZE_DOWN); }
            case WEARY -> { if (from == Hold.UP && !fast) next.add(TIRED_DOWN); }
            case WAIT -> next.add(MOUNT_CROUCH);
            case RUN -> { if (from == Hold.UP || from == Hold.WEARY) next.add(GO_DOWN); }
            case AIR -> next.add(from == Hold.RUN ? RUN_JUMP : JUMP);
            default -> {}
        }
        next.removeIf(one -> !one.has(set));
        if (to != Hold.AIR && to != Hold.RUN) rode = 0;
        // on the move there is no time to get up or to lift its head at leisure
        if (fast || to == Hold.AIR) while (next.size() > 1) next.poll();
        if (fast && (from == Hold.GRAZE || from == Hold.DRINK)) next.clear();
        if (next.isEmpty()) return;
        CourserClip first = next.poll();
        set(first, from == Hold.AIR || to == Hold.AIR ? 2 : 3, first.ticks(set));
    }

    private static boolean idle(CourserClip clip) {
        return switch (clip) { case LOOK_AROUND, PREEN, SHAKE, STRETCH, CALL, TRIP, TRIP_UP, PRANCE, HEAD_TOSS, PAW_GROUND -> true; default -> false; };
    }
    private CourserClip loop(Frame f) {
        double pace = Math.abs(f.pace), own = CourserAge.pace(scale);
        running = clip == RUN && days < CourserAge.Stage.CHILD.fromDay + 3 ? running + 1 : pace > .02 ? running : 0;
        switch (hold) {
            case SWIM: return pace < .03 ? SWIM_IDLE : SWIM;
            case AIR: return FALL;
            case GRAZE: return GRAZE;
            case DRINK: return DRINK;
            case LIE: return own(SIT);
            case SLEEP: return SLEEP;
            case WAIT: return MOUNT_WAIT;
            case WEARY: return pace < .012 ? TIRED : WALK_TIRED;
            case RUN:
                if (!SPRINT.has(set)) return RUN;
                // between the two whichever is nearer, and it does not go back and forth
                return pace > (clip == SPRINT ? 15.2 : 16.6) / 20 * own ? SPRINT : RUN;
            default:
        }
        if (f.pace < -.012) return own(BACK_UP) == IDLE ? WALK : BACK_UP;
        if (pace < .012) {
            if (Math.abs(f.turned) > 1) return f.turned < 0 ? TURN_LEFT : TURN_RIGHT;
            if (running > 16 && TRIP.has(set) && random.nextInt(3) == 0) {
                running = 0;
                once(TRIP);
                if (TRIP_UP.has(set)) next.add(TRIP_UP);
                return clip;
            }
            running = 0;
            return stands(f);
        }
        still = 0;
        if (young()) return pace > gate(WALK, RUN) * (clip == RUN ? .85 : 1.2) ? RUN : WALK;
        if (pace > gate(WALK, TROT) * (clip == TROT ? .85 : 1.15)) return TROT;
        return f.loaded ? WALK_LOADED : WALK;
    }
    private double gate(CourserClip a, CourserClip b) { return Math.sqrt(a.pace(set) * b.pace(set)) * drawn(); }
    /** How far a stride of it goes beside one of the body its clips were drawn for. */
    private double drawn() { return scale / CourserAge.drawn(set); }

    /** Nothing on its mind: it looks about, and now and then sees to itself. */
    private CourserClip stands(Frame f) {
        if (f.mood == CourserMood.ALERT) return own(IDLE_ALERT);
        if (++still < 120 || still % 40 != 0 || random.nextInt(young() ? 4 : 7) != 0) return IDLE;
        still = 0;
        int roll = random.nextInt(young() ? 12 : 10);
        CourserClip habit = roll < 4 ? LOOK_AROUND : roll < 6 ? SHAKE : roll < 8 ? PREEN : roll < 9 ? STRETCH : roll < 10 ? PAW_GROUND : roll < 11 ? CALL : HEAD_TOSS;
        if (!habit.has(set)) habit = LOOK_AROUND;
        once(habit);
        return clip;
    }
    private void once(CourserClip what) { set(what, 5, what.ticks(set) + 2); }

    private void set(CourserClip to, int blendTicks, int ticks) {
        if (to == clip) serial++;
        clip = to;
        blend = blendTicks;
        left = ticks;
        rate = 1;
    }
    /** A gait goes as fast as the ground goes by under it. */
    private double rate(CourserClip gait, double pace) {
        if (gait == SWIM) return Math.clamp(Math.abs(pace) / (CourserTuning.SWIM_FAST * CourserAge.pace(scale)), .55, 1.2);
        double natural = Math.abs(gait.pace(set)) * drawn();
        return natural == 0 ? 1 : Math.clamp(Math.abs(pace) / natural, .45, 1.9);
    }
}
