package dev.zsskayr.merlins_inferno.entity.hyde;

import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;

/**
 * Per-Hyde visual state. Sampled once per client tick, never used by travel or networking. What it does with itself at
 * rest is {@link HydeLife}'s; here its movement picks the clip, worn the way its build and mood have it.
 */
public final class HydeMotion {
    private HydeMovementState last = IDLE;
    private int air, recovery;
    private boolean runningLaunch, falling, initialized;
    private float speed, yaw, descent, previousTurn, turn, previousLoad, load;
    private String clip = "idle", gait = "idle";
    private final HydeLife life = new HydeLife();
    private final HydeExpression expression = new HydeExpression();
    /** Ticks since it last stood still, and for how long it has been galloping. */
    private int moving = 1000, dash, push, sinceWalk = 1000, sinceBite = 1000;
    private String mood = "walk", bite = "bite", staged = "";
    private int fade = 2, serial, stagedTicks, eating, notEating, drinking, easing;
    private boolean ate, dead, biting;
    private float held;
    private int heldAge = 100, struckAge = 100, struckSide;
    private boolean struckHard;
    private double rate = 1;
    private boolean flare;
    private float previousBank, bank, strafe;
    private int wetTicks, dryDelay;
    private double dryTicks;
    private double stridePhase;
    private String drying;
    /** Days old: grown until told. Its legs for its size, for the length of a stride. */
    private double days = 25, legs = 1;
    private int running, clipAge, shownSerial;
    private String shown = "";
    private float previousLift, lift, previousSpin, spin;

    /** How old it is: which gaits it has, and how far they carry it. */
    public void age(double days, boolean female) {
        this.days = days;
        legs = HydeAge.stride(days, female);
    }
    /** Its first days, and those of a cub: until then it walks and runs in its own way. */
    private static final double WADDLES = 2.24, BOUNDS = 10.5;
    private String youth() { return youth(days); }
    /** What its own clips begin with at an age, or null once it has none. */
    public static String youth(double days) { return days < WADDLES ? "baby" : days < BOUNDS ? "child" : null; }
    /** Between the walk and the run of a young one: whichever is nearer its own pace. */
    private String youngGait(String who, boolean ran) {
        var walk = HydeLibrary.clip(who + "_walk");
        var run = HydeLibrary.clip(who + "_run");
        double middle = Math.sqrt(walk.stride() / walk.ticks() * run.stride() / run.ticks()) * (ran ? .85 : 1.1);
        return who + (speed / legs > middle ? "_run" : "_walk");
    }
    private static boolean runs(String clip) { return clip.endsWith("_run") && (clip.startsWith("baby") || clip.startsWith("child")); }

    /** 0 on the ground, 1 where nothing holds its feet: what the body of another age is stood on. Drawing only. */
    public float lift(float partial) { return previousLift + partial * (lift - previousLift); }
    /** Degrees the whole of it has gone round after its own tail. Drawing only. */
    public float spin(float partial) { return previousSpin + partial * (spin - previousSpin); }

    /** What the clip under way does with the whole of it, after everything else has been settled. */
    private void carry(HydeMovementState state) {
        String playing = clip();
        if (!playing.equals(shown) || serial() != shownSerial) {
            shown = playing;
            shownSerial = serial();
            clipAge = -blend();
        } else clipAge++;
        var playedClip = HydeLibrary.clip(playing);
        previousLift = lift;
        lift += .4F * ((state == JUMP || state == GLIDE || state.swimming() ? 1 : 0) - lift);
        if (playedClip != null && playedClip.air() != null)
            lift = Math.max(state == JUMP ? lift : 0, playedClip.air()[Math.clamp(clipAge, 0, playedClip.air().length - 1)]);
        if (lift < .01F) lift = 0;
        previousSpin = spin;
        if (playedClip != null && playedClip.turn() != 0) spin = playedClip.turn() * Math.clamp(clipAge / (float) playedClip.ticks(), 0, 1);
        else if (spin != 0) {
            // Done, it faces as it did. Called away half round, it swings on to there the short way.
            float left = (float) Math.IEEEremainder(spin, 360);
            previousSpin = left;
            spin = Math.abs(left) < 1 ? 0 : left * .6F;
        }
    }

    /** Client-only: the ground is close under a glide. */
    public void flare(boolean approachingGround) { flare = approachingGround; }

    public HydeLife life() { return life; }
    public HydeExpression expression() { return expression; }
    public void persona(HydeLife.Persona persona) { life.persona(persona); }
    public void scene(HydeLife.Scene scene) { life.scene(scene); }

    /** Something the server reported. Meat it has just finished is swallowed once it stops eating. */
    public void on(HydeLife.Event event) {
        if (event == HydeLife.Event.ATE) ate = true;
        else life.on(event);
    }
    /** A blow landed: -1 from its left, 1 from its right, 0 from ahead, behind or nowhere. */
    public void struck(int side, boolean hard) {
        struckSide = side;
        struckHard = hard;
        struckAge = 0;
        life.fight();
    }
    /** How far the jump is wound up, or negative. It is remembered for the take-off that follows. */
    public void winding(float charge) {
        if (charge >= 0) {
            held = charge;
            heldAge = 0;
        } else heldAge++;
    }
    public boolean howls() { return howls; }
    /** Development: plays this clip over everything else until it is cleared with an empty name. */
    public void stage(String clip) {
        staged = clip;
        stagedTicks = 0;
        serial++;
    }
    private boolean led, ledShut, howls;
    private int ledTicks;
    /** What a scene has it do, whether its eyes are shut in it, and whether it howls; null once it is let go. */
    public void led(String clip, boolean shut, boolean howling) {
        // now and then it blinks, as it would by itself
        ledShut = shut || ++ledTicks % 97 < 3;
        howls = howling;
        if (clip == null ? led : !clip.equals(staged)) stage(clip == null ? "" : clip);
        led = clip != null;
    }
    /**
     * It fell and waits on its side for its owner, breathing hard, or it is let up again. First seen like that, it has been
     * lying there. The falls end as sleep_side begins, and side_rise takes over from that.
     */
    public void fallen(boolean down) {
        if (dead || down == fallen) return;
        fallen = down;
        drying = null;
        if (!down) {
            life.raise();
            recovery = air = 0;
            return;
        }
        life.collapse();
        falls = initialized ? fall() : 0;
        if (falls == 0) lies(0);
    }
    private int fall() {
        clip = gait = moving > 4 && speed > .24F ? "death_run" : "death";
        fade = 2;
        rate = 1;
        serial++;
        return HydeLibrary.ticks(clip) + fade;
    }
    private void lies(int blend) {
        clip = gait = LYING;
        fade = blend;
        rate = LABOURED;
        serial++;
    }
    /** Ticks its rise takes on every machine: off its side, off its belly, and the blends between. */
    public static final int RISES = 84;
    private static final String LYING = "sleep_side";
    /** Its breath as it lies there, against that of its sleep. */
    private static final double LABOURED = 1.7;
    private boolean fallen;
    private int falls;

    public void die() {
        if (dead) return;
        dead = true;
        drying = null;
        if (fallen) {
            // Nobody came. It is down already: only its breath stops.
            if (clip.equals(LYING)) rate = 0;
            return;
        }
        clip = gait = moving > 4 && speed > .24F ? "death_run" : "death";
        fade = 2;
        rate = 1;
        serial++;
    }

    public void tick(HydeMovementState state, float velocity, float facing, double dy, int hurt) {
        settle(state, velocity, facing, dy, hurt);
        carry(state);
    }
    private void settle(HydeMovementState state, float velocity, float facing, double dy, int hurt) {
        if (dead || fallen) {
            if (!dead && falls > 0 && --falls == 0) lies(6);
            // The fall has the body to itself: what was laid over it fades out.
            previousTurn = turn;
            previousLoad = load;
            previousBank = bank;
            turn *= .7F;
            load *= .7F;
            bank *= .7F;
            return;
        }
        String before = clip;
        boolean resting = false, bites = biting && !(state == JUMP || state == GLIDE || state == IMPACT);
        biting = false;
        if (!staged.isEmpty() && ++stagedTicks > HydeLibrary.ticks(staged) + 16) {
            stagedTicks = 0;
            if (!HydeLibrary.loops(staged)) serial++;
        }
        struckAge++;
        sinceBite++;
        moving++;
        sinceWalk++;
        if (push > 0) push--;
        boolean airborne = state == JUMP || state == GLIDE;
        previousTurn = turn;
        previousLoad = load;
        float change = initialized ? (float) HydeLocomotion.wrap(facing - yaw) : 0;
        previousBank = bank;
        float strength = switch (state) {
            case GLIDE -> 1F;
            case SPRINT, DRIFT_LEFT, DRIFT_RIGHT -> .32F;
            case RUN -> .20F;
            default -> 0F;
        };
        float target = strength * clamp(change / (state == GLIDE ? 4F : 9F) - .55F * strafe)
                * Math.min(1, velocity / .45F);
        strafe = 0;
        bank += .18F * (target - bank);
        turn += .36f * (clamp(-change / (airborne ? 4f : 10f)) - turn);
        load += .42f * ((initialized && !airborne ? clamp((velocity - speed) * 18) : 0) - load);
        speed = velocity;
        yaw = facing;
        initialized = true;
        if (bites) {
            if (sinceBite > 1) {
                bite = life.pick("bite");
                serial++;
                life.fight();
            }
            sinceBite = air = recovery = eating = drinking = 0;
            clip = bite;
        } else if (state.swimming() || state.climbing() || state == EXHAUSTED_EXTREME) {
            air = recovery = 0;
            clip = state.animation();
        } else if (airborne) {
            if (air++ == 0) {
                runningLaunch = speed > .21;
                descent = 0;
                falling = dy < -.06;
            }
            descent = state == GLIDE ? (float)Math.max(0, -dy) : Math.max(descent, (float) -dy);
            falling |= state == GLIDE || dy < -.035 || air > 9;
            boolean cub = days >= 3 && days < 8, teen = days >= 8 && days < 15;
            if (state == GLIDE) clip = flare && dy <= 0 ? "fall" : teen ? "teen_glide" : "glide";
            // A young one's leap is all one thing until the ground comes, unless that is a long way.
            else if (air > 1 && air < 16 && (clip.equals("child_leap") || clip.equals("teen_leap"))) { }
            else if (falling) clip = air > 26 && descent > .7 ? "fall_long" : "fall";
            else if (air == 1 && runningLaunch && (cub || teen)) clip = cub ? "child_leap" : "teen_leap";
            else if (air == 1) clip = heldAge <= 4 && held >= (life.persona().is("explosive") ? .6F : .8F) ? "jump_high"
                    : runningLaunch ? "jump_run" : "jump";
            recovery = 0;
        } else if (state == IMPACT) {
            if (last != IMPACT) recovery = 9;
            clip = "impact";
            air = 0;
        } else if (air >= 3 || (state == LANDING && last != LANDING)) {
            boolean hard = descent > .33;
            boolean leapt = before.equals("child_leap") || before.equals("teen_leap") || before.equals("teen_glide");
            clip = leapt ? before.startsWith("teen") ? "teen_land" : "child_land" : hard ? "landing_heavy" : speed > .15 ? "landing" : life.pick("land");
            recovery = leapt ? HydeLibrary.ticks(clip) : speed > .15 ? 4 : hard ? 10 : clip.equals("stumble") ? 17 : 7;
            air = 0;
        } else {
            air = 0;
            boolean still = state == IDLE || state == SIT || state == LIE;
            if (hurt >= 9 && state == IDLE && !clip.startsWith("hurt")) {
                boolean known = struckAge < 5;
                clip = !known ? "hurt" : struckHard ? "hurt_heavy" : struckSide < 0 ? "hurt_left" : struckSide > 0 ? "hurt_right" : "hurt";
                recovery = clip.equals("hurt") ? 10 : HydeLibrary.ticks(clip);
            } else if (recovery > 0 && (state == IDLE || state == LANDING || state == BRAKE)) {
                recovery--;
            } else {
                recovery = 0;
                if (state == EAT) clip = eat();
                else if (state == DRINK) clip = drinking++ < HydeLibrary.ticks("drink_reach") ? "drink_reach" : "drink";
                else if (eating > 0 && still && ++notEating <= 2) { /* The next piece is on its way to its jaws. */ }
                else if (still) {
                    if (eating > 0 && ate) life.swallow();
                    // Only a head that got as far as the pool comes up dripping.
                    else if (drinking > HydeLibrary.ticks("drink_reach")) life.rise();
                    else if (state == IDLE && running > 14 && days < 3 && life.trip()) { /* Down it goes. */ }
                    // Its wind is back. One still blowing only straightens into its panting, slowly.
                    else if (state == IDLE && spent(before) && !life.winded()) life.recover(before.equals("exhausted_extreme") ? 9 : 6);
                    eating = 0;
                    ate = false;
                    resting = true;
                    moving = 0;
                    // Shaking itself dry comes before anything else it might feel like doing.
                    if (state != IDLE || !"dry_idle".equals(drying)) clip = life.rest(state);
                } else if (state == THREAT) clip = life.perform("threat");
                else if (state == EXHAUSTED && (easing > 0 || before.equals("exhausted_extreme"))) {
                    // Off the ground first: the collapse does not turn into mere tiredness in a blink.
                    if (easing == 0) easing = HydeLibrary.ticks("exhausted_ease") + 4;
                    clip = --easing > 0 ? "exhausted_ease" : "exhausted";
                }
                else clip = stride(state);
                if (state == BRAKE && last != BRAKE) recovery = clip.equals("brake_hard") ? 13 : 8;
            }
        }
        running = runs(clip) ? running + 1 : state == BRAKE ? running : 0;
        if (state != EAT && state != IDLE && state != SIT && state != LIE) eating = 0;
        if (state != DRINK) drinking = 0;
        if (state != EXHAUSTED) easing = 0;
        if (state != THREAT && state != EAT) life.performed();
        dash = state == SPRINT || state == CHARGE ? dash + 1 : state == BRAKE ? dash : 0;
        if (resting) {
            fade = life.fade();
            if (spent(before) && !clip.equals(before) && !clip.equals("exhausted_recover")) fade = Math.max(fade, 10);
            gait = life.attentive() && life.posture() == HydeLife.Posture.STAND ? "idle" : clip;
        } else {
            int rising = life.interrupt();
            if (!clip.equals(before)) fade = Math.max(hurt >= 9 ? 1 : rising, fade(clip));
            // A head hanging that low takes a moment to come up, even into a stride.
            if (spent(before) && !spent(clip) && fade > 1) fade = Math.max(fade, 5);
            gait = base(clip);
        }
        last = state;
        // Contact distances in model units. Vanilla unmounted movement reports post-friction speed.
        rate = switch (gait) {
            case "swim" -> Math.max(.65, Math.min(1.6, .4 + .6 * speed / HydeLocomotion.SWIM_SPEED));
            case "climb" -> Math.min(1.8, 1 + .35 * Math.max(0, speed / HydeLocomotion.CLIMB_SPEED - 1));
            case "walk" -> cadence(.95, 23);
            case "trot" -> cadence(.65, 41);
            case "run" -> cadence(.55, 55);
            case "sprint" -> cadence(.45, 79);
            case "drift_left", "drift_right" -> .68 + speed * .72;
            default -> {
                var own = youth() == null ? null : HydeLibrary.clip(gait);
                yield own == null || own.stride() == 0 || state == GLIDE ? 1 : Math.clamp(speed * own.ticks() / (own.stride() * legs), .4, 2.2);
            }
        };
    }

    /** Standing with nothing left, in any of its stages. */
    private static boolean spent(String clip) {
        return clip.equals("exhausted") || clip.equals("exhausted_extreme") || clip.equals("exhausted_ease");
    }

    /** Head down, then tearing and chewing for as long as it lasts. */
    private String eat() {
        notEating = 0;
        ate = false;
        if (eating++ < 9) return "eat_reach";
        return life.perform("eat");
    }

    private String stride(HydeMovementState state) {
        String base = state.animation();
        switch (state) {
            case BRAKE -> {
                // Only a real gallop needs the haunches to stop it.
                if (last == BRAKE && clip.equals("brake_hard")) return clip;
                return last != BRAKE && dash >= 20 && speed > .28F ? "brake_hard" : base;
            }
            case WALK, TROT, RUN, SPRINT -> { }
            default -> { return base; }
        }
        String who = youth();
        if (who != null) return youngGait(who, running > 0);
        if ((state == RUN || state == SPRINT) && moving <= 12 && push == 0 && !life.persona().is("sluggish") && !life.wounded()) {
            moving = 1000;
            push = 7;
            return life.persona().is("explosive") ? "launch_burst" : "launch";
        }
        if (push > 0 && clip.startsWith("launch")) return clip;
        if (state == WALK) {
            if (sinceWalk > 20) mood = life.pick("walk");
            sinceWalk = 0;
            if (life.wounded()) return "walk_limp";
            if (!mood.equals("walk") && !life.ridden()) return mood;
        }
        return life.style().equals("plain") ? base : base + "_" + life.style();
    }

    /** The approved gait under a style or a mood: same stride, same cadence. */
    private static String base(String clip) {
        for (String gait : new String[]{"walk", "trot", "run", "sprint"})
            if (clip.equals(gait) || clip.startsWith(gait + "_")) return gait;
        return clip;
    }

    private static float clamp(float x) { return Math.max(-1, Math.min(1, x)); }
    private double cadence(double duration, double stride) {
        return Math.max(.34, Math.min(1.75, speed * 320 * duration / (stride * legs)));
    }
    public float turn(float partial) { return previousTurn + partial * (turn - previousTurn); }
    public float load(float partial) { return previousLoad + partial * (load - previousLoad); }
    /** Its jaws are at work in the tick about to be sampled. */
    public void bite() { biting = true; }

    /** Where it looks and how it carries itself, after {@link #tick}. Yaw is positive to its right, pitch downwards. */
    public void express(boolean watching, float yaw, float pitch) {
        boolean rests = last == IDLE || last == SIT || last == LIE;
        boolean free = !dead && !fallen && staged.isEmpty() && drying == null && sinceBite > 1 && recovery == 0 && eating == 0
                && (rests ? life.attentive() : last == WALK || last == TROT);
        expression.tick(life, watching && free && !clip.equals("lie_chin"), yaw, pitch,
                free && !life.posture().down(), life.winded(), dead);
    }
    /** Whether its head is free to say something, over whatever its body is doing. */
    public boolean signs() {
        boolean rests = last == IDLE || last == SIT || last == LIE;
        return !dead && !fallen && staged.isEmpty() && sinceBite > 1 && eating == 0 && !(rests && (life.asleep() || life.answers()));
    }
    public void cameraStrafe(float input) { strafe = input; }
    public float bank(float partial) { return previousBank + partial * (bank - previousBank); }
    public void stridePhase(double ticks) { stridePhase = ticks; }

    /** Arm once per immersion. Wait for a steady gait on shore so accelerating through trot can reach sprint. */
    public void updateDrying(java.util.function.ToIntFunction<String> duration) {
        if (last.swimming()) {
            wetTicks = 100;
            dryDelay = 8;
            drying = null;
            return;
        }
        if (drying == null && wetTicks == 0) return;
        String candidate = switch (gait) {
            case "idle" -> "dry_idle";
            case "walk", "trot" -> "dry_trot";
            case "run" -> "dry_run";
            case "sprint" -> "dry_sprint";
            default -> null;
        };
        if (drying != null) {
            dryTicks -= rate;
            if (!drying.equals(candidate) || dryTicks <= 0) drying = null;
            return;
        }
        wetTicks--;
        if (candidate == null || dryDelay-- > 0 || Math.abs(load) > .18F && wetTicks > 65) return;
        // Switch to the matching authored stride near the cycle boundary, not halfway through a foot plant.
        if (!candidate.equals("dry_idle")) {
            int cycle = duration.applyAsInt(gait);
            if (cycle > 0 && stridePhase % cycle > rate && cycle - stridePhase % cycle > rate) return;
        }
        dryTicks = duration.applyAsInt(candidate);
        if (dryTicks > 0) dryTicks += blend() * rate;
        if (dryTicks > 0) drying = candidate;
        wetTicks = 0;
    }
    public boolean eyesShut() { return led ? ledShut : staged.startsWith("sleep_") || staged.equals("baby_sleep") || staged.isEmpty() && expression.eyesShut(); }
    public String clip() { return !staged.isEmpty() ? staged : drying != null ? drying : clip; }
    /** Moves on whenever the same clip has to start over. */
    public int serial() { return serial + (drying != null || !staged.isEmpty() ? 0 : life.serial()); }
    public double rate() { return staged.isEmpty() ? rate : 1; }
    public int blend() { return staged.isEmpty() ? fade : 3; }
    private int fade(String clip) {
        return switch (clip) {
            case "jump", "jump_run", "jump_high", "landing", "landing_heavy", "impact", "hurt", "hurt_left", "hurt_right", "hurt_heavy" -> 1;
            case "fall" -> flare ? 4 : 2;
            case "fall_long", "stumble", "exhausted", "exhausted_extreme" -> 4;
            case "exhausted_ease" -> 5;
            case "eat_reach", "drink_reach", "growl", "snarl", "snap", "guard" -> 3;
            default -> 2;
        };
    }
}
