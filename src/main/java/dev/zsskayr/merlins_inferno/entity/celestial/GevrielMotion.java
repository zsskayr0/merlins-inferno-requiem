package dev.zsskayr.merlins_inferno.entity.celestial;

/** Visual state per Messenger. Distances come from actual client displacement, never from the animation. */
public final class GevrielMotion {
    /** About 1.3 times Cain's rendered height (2.8 blocks): 3.7 blocks standing, 4.3 levitating. */
    public static final float SCALE = 1.64f;
    public static final int DEATH_TICKS = 104;
    public static final int INTRO_TICKS = 128;

    /** Server cues for authored actions. NONE releases control to normal locomotion. */
    public enum Cue {
        NONE, MANIFESTATION, CAST_PREPARE, CAST_RELEASE, CAST_LEFT, CAST_RIGHT, CAST_UP, CAST_DOWN,
        WING_OPEN, WING_FOLD, WING_FLAP, WING_ASSISTED_ASCENSION, WING_ASSISTED_DASH,
        AERIAL_DASH, AERIAL_ATTACK, EVADE_LEFT, EVADE_RIGHT, MELEE_ATTACK;

        public final String clip = name().toLowerCase(java.util.Locale.ROOT);
    }

    private static final int NEVER = -1_000_000;
    private int strike = NEVER, hurt = NEVER, transition = NEVER, turn = NEVER, strideChange = NEVER;
    private int airborneTicks, quietTicks, movingTicks, glideChange = NEVER;
    private boolean airborne, moving, turningLeft, wasSwinging;
    private float speed, run, oldRun, weight, oldWeight, air, oldAir, accumulatedYaw;
    private double phase, advance;
    private long interrupted = Long.MIN_VALUE;

    public void tick(int tick, double distance, float yaw, boolean grounded, boolean combat, boolean swinging,
                     boolean hit, long now, Cue cue, long start) {
        if (distance > 1.5) distance = 0; // Altar leash or teleport.
        boolean newStrike = swinging && !wasSwinging;
        wasSwinging = swinging;
        if (newStrike) strike = tick;
        if (hit) hurt = tick;
        if ((newStrike || hit) && cue == Cue.MANIFESTATION) interrupted = start;
        boolean arriving = cue == Cue.MANIFESTATION && start != interrupted && now - start < INTRO_TICKS;
        airborneTicks = grounded ? 0 : airborneTicks + 1;
        quietTicks = combat || !grounded || arriving ? 0 : quietTicks + 1;
        boolean hover = arriving || combat || airborneTicks >= 5 || (airborne && quietTicks < 24);
        if (hover != airborne) {
            airborne = hover;
            transition = arriving ? NEVER : tick;
            turn = NEVER;
        }
        oldAir = air;
        air = arriving ? 1 : approach(air, airborne ? 1 : 0, .1f);
        if (arriving) oldAir = 1;
        speed += .36f * ((float) distance - speed);
        oldWeight = weight;
        oldRun = run;
        boolean stepping = speed > (moving ? .009f : .025f);
        if (stepping != moving) {
            moving = stepping;
            strideChange = glideChange = tick;
        }
        movingTicks = moving ? movingTicks + 1 : 0;
        weight = approach(weight, moving ? 1 : 0, .19f);
        run = approach(run, speed > (run > .5f ? .149f : .19f) ? 1 : 0, .17f);
        phase = (phase + advance) % 1;
        advance = distance * 16 / (SCALE * (14.4 + 7 * run));
        accumulatedYaw = Math.abs(yaw) > 90 || !moving || !airborne ? 0 : .81f * accumulatedYaw + yaw;
        if (Math.abs(accumulatedYaw) > 31 && tick - turn >= 32) {
            turningLeft = accumulatedYaw < 0;
            turn = tick;
            accumulatedYaw = 0;
        }
    }

    private static float approach(float from, float to, float amount) {
        return from + Math.clamp(to - from, -amount, amount);
    }

    public static float fade(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public float phase(float partial) { return (float)((phase + advance * partial) % 1); }
    public float walk(float partial) { return oldWeight + (weight - oldWeight) * partial; }
    public float run(float partial) { return oldRun + (run - oldRun) * partial; }
    public float air(float partial) { return oldAir + (air - oldAir) * partial; }

    public record Action(String clip, float seconds, float weight) {}

    private static Action timed(String name, float tick, float length, float fadeIn, float fadeOut) {
        if (tick < 0 || tick >= length) return null;
        float mix = fadeIn == 0 ? 1 : fade(tick / fadeIn);
        if (fadeOut > 0) mix *= fade((length - tick) / fadeOut);
        return new Action(name, tick / 20, mix);
    }

    public Action locomotion(float age) {
        float since = age - transition;
        if (airborne) {
            if (since < 52) return timed("ascension", since, 52, 5, 9);
            if (moving && age - turn < 32)
                return timed(turningLeft ? "turn_left" : "turn_right", age - turn, 32, 6, 6);
            if (!moving) return timed("flight_stop", age - glideChange, 36, 6, 8);
            if (movingTicks <= 24) return timed("floating_start", age - glideChange, 24, 5, 6);
            if (run > .7f) return timed("flight_start", age - glideChange - 24, 28, 6, 7);
        } else {
            if (since < 38) return timed("descent", since, 38, 6, 0);
            if (since < 68) return timed("landing", since - 38, 30, 0, 7);
            if (run < .3f) return timed(moving ? "walk_start" : "walk_stop", age - strideChange,
                    moving ? 24 : 22, 5, 8);
        }
        return null;
    }

    public Action action(float age, Cue cue, long start, float elapsed, int deathTime, boolean dead, float partial) {
        if (dead) return new Action("death", (deathTime + partial) / 20, fade((deathTime + partial) / 5));
        if (cue == Cue.MANIFESTATION && start != interrupted && elapsed < INTRO_TICKS)
            return timed("manifestation", elapsed, INTRO_TICKS, 0, 10);
        // A vanilla swing has no wind-up packet. Bring contact forward and recover before the next swing.
        float strikeAge = age - strike;
        boolean authoredStrike = (cue == Cue.MELEE_ATTACK && elapsed < 32) || (cue == Cue.AERIAL_ATTACK && elapsed < 42);
        if (strikeAge >= 0 && strikeAge < 18 && !authoredStrike) {
            float seconds = strikeAge < 3 ? .76f * strikeAge / 3 : .76f + .84f * (strikeAge - 3) / 15;
            return new Action("melee_attack", seconds, fade((strikeAge + 1) / 3) * fade((18 - strikeAge) / 5));
        }
        float sinceHit = age - hurt;
        if (sinceHit < 14 && sinceHit >= 0) {
            boolean flying = air > .5f;
            return new Action(flying ? "hurt_air" : "hurt_ground", sinceHit * (flying ? 1.3f : 1.1f) / 14,
                    fade((sinceHit + 1) / 3) * fade((14 - sinceHit) / 4));
        }
        return switch (cue) {
            case NONE, MANIFESTATION -> null;
            case CAST_PREPARE -> elapsed < 36 ? timed(cue.clip, elapsed, 36, 5, 0)
                    : new Action("cast_sustain", (elapsed - 36) / 20, 1);
            case CAST_RELEASE, CAST_LEFT, CAST_RIGHT, CAST_UP, CAST_DOWN -> timed(cue.clip, elapsed, 40, 0, 7);
            case WING_FLAP, WING_ASSISTED_DASH -> {
                int end = cue == Cue.WING_FLAP ? 28 : 38;
                yield elapsed < end ? timed(cue.clip, elapsed, end, 4, 0)
                        : timed("wing_recovery", elapsed - end, 32, 0, 7);
            }
            case WING_OPEN, WING_ASSISTED_ASCENSION, AERIAL_DASH -> timed(cue.clip, elapsed, 48, 6, 6);
            case WING_FOLD -> timed(cue.clip, elapsed, 40, 5, 6);
            case AERIAL_ATTACK -> timed(cue.clip, elapsed, 42, 5, 6);
            case EVADE_LEFT, EVADE_RIGHT -> timed(cue.clip, elapsed, 28, 4, 6);
            case MELEE_ATTACK -> timed(cue.clip, elapsed, 32, 4, 6);
        };
    }
}
