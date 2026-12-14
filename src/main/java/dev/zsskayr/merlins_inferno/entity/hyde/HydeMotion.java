package dev.zsskayr.merlins_inferno.entity.hyde;

import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;

/** Per-Hyde visual state. Sampled once per client tick, never used by travel or networking. */
public final class HydeMotion {
    private HydeMovementState last = IDLE;
    private int rest, air, recovery, gesture, visits;
    private boolean runningLaunch, falling, initialized;
    private float speed, yaw, descent, previousTurn, turn, previousLoad, load;
    private String clip = "idle";
    private double rate = 1;
    private float previousPitch, slopePitch, previousHeight, slopeHeight;
    private boolean flare;
    private float previousBank, bank, strafe;
    private int wetTicks, dryDelay;
    private double dryTicks;
    private double stridePhase;
    private String drying;

    /** Client-only terrain probes in blocks; interpolate between ticks just like the mount. */
    public void terrain(float front, float back, boolean approachingGround) {
        previousPitch = slopePitch;
        previousHeight = slopeHeight;
        slopePitch += .54F * ((back - front) * .48F - slopePitch);
        slopeHeight += .54F * ((front + back) * 7F - slopeHeight);
        flare = approachingGround;
    }

    public float pitch(float partial) { return previousPitch + partial * (slopePitch - previousPitch); }
    public float height(float partial) { return previousHeight + partial * (slopeHeight - previousHeight); }

    public void tick(HydeMovementState state, float velocity, float facing, double dy,
                     int hurt, boolean companion, int seed) {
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
        if (state != IDLE) {
            rest = gesture = 0;
        }
        if (state.swimming() || state.climbing() || state == EXHAUSTED_EXTREME) {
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
            if (state == GLIDE) clip = flare && dy <= 0 ? "fall" : "glide";
            else clip = falling ? "fall" : runningLaunch ? "jump_run" : "jump";
            recovery = 0;
        } else if (state == IMPACT) {
            if (last != IMPACT) recovery = 9;
            clip = "impact";
            air = 0;
        } else if (air >= 3 || (state == LANDING && last != LANDING)) {
            boolean hard = descent > .33;
            clip = hard ? "landing_heavy" : "landing";
            recovery = speed > .15 ? 4 : hard ? 10 : 7;
            air = 0;
        } else {
            air = 0;
            if (hurt >= 9 && state == IDLE && !clip.equals("hurt")) {
                clip = "hurt";
                recovery = 10;
                gesture = 0;
            } else if (recovery > 0 && (state == IDLE || state == LANDING || state == BRAKE)) {
                recovery--;
            } else {
                recovery = 0;
                if (state == IDLE) {
                    if (gesture > 0) {
                        gesture--;
                    } else if (++rest >= 134 + Math.floorMod(seed * 31 + visits * 73, 107)) {
                        visits++;
                        rest = 0;
                        clip = visits % 2 == 0 ? "sniff" : companion ? "trust" : "alert";
                        gesture = switch (clip) { case "sniff" -> 58; case "trust" -> 49; default -> 63; };
                    } else clip = "idle";
                } else {
                    clip = state.animation();
                    if (state == BRAKE && last != BRAKE) recovery = 8;
                }
            }
        }
        last = state;
        // Contact distances in model units. Vanilla unmounted movement reports post-friction speed.
        rate = switch (clip) {
            case "swim" -> Math.max(.65, Math.min(1.6, .4 + .6 * speed / HydeLocomotion.SWIM_SPEED));
            case "climb" -> Math.min(1.8, 1 + .35 * Math.max(0, speed / HydeLocomotion.CLIMB_SPEED - 1));
            case "walk" -> cadence(.95, 23);
            case "trot" -> cadence(.65, 41);
            case "run" -> cadence(.55, 55);
            case "sprint" -> cadence(.45, 79);
            case "drift_left", "drift_right" -> .68 + speed * .72;
            default -> 1;
        };
    }

    private static float clamp(float x) { return Math.max(-1, Math.min(1, x)); }
    private double cadence(double duration, double stride) {
        return Math.max(.34, Math.min(1.75, speed * 320 * duration / stride));
    }
    public float turn(float partial) { return previousTurn + partial * (turn - previousTurn); }
    public float load(float partial) { return previousLoad + partial * (load - previousLoad); }
    public void bite() {
        if (last != JUMP && last != GLIDE && last != IMPACT) {
            clip = "bite";
            rate = 1;
            recovery = gesture = 0;
        }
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
        String candidate = switch (clip) {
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
            int cycle = duration.applyAsInt(clip);
            if (cycle > 0 && stridePhase % cycle > rate && cycle - stridePhase % cycle > rate) return;
        }
        dryTicks = duration.applyAsInt(candidate);
        if (dryTicks > 0) dryTicks += blend() * rate;
        if (dryTicks > 0) drying = candidate;
        wetTicks = 0;
    }
    public String clip() { return drying != null ? drying : clip; }
    public double rate() { return rate; }
    public int blend() {
        return switch (clip) {
            case "jump", "jump_run", "landing", "landing_heavy", "impact", "hurt" -> 1;
            case "glide" -> 2;
            case "sit" -> 10;
            case "lie" -> 15;
            case "fall" -> flare ? 4 : 2;
            case "idle", "sniff", "alert", "trust", "exhausted" -> 4;
            default -> 2;
        };
    }
}
