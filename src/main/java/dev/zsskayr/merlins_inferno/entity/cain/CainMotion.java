package dev.zsskayr.merlins_inferno.entity.cain;

/** Per-entity visual clock. No client types, decisions about damage or changes to navigation. */
public final class CainMotion {
    public static final int LEAD = 6;
    public static final int PACT_TICKS = 160;
    private static final int NEVER = -100000;
    public static final float MODEL_SCALE = 1.32F;
    // One complete stride in model pixels, converted to blocks at the rendered scale.
    private static final double WALK = 28.88251395 * MODEL_SCALE / 16;
    private static final double RUN = 38.99139383 * MODEL_SCALE / 16;
    private static final double FAST = RUN * 1.4 * 1.4 * .5 / .6;

    private int windup = NEVER, impact = NEVER, stanceChange = NEVER, release = NEVER;
    private int turn = NEVER, pactAge = -1;
    private boolean engaged, pact, left;
    private float speed, yawSum, motion, oldMotion, run, oldRun;
    private double phase, advance;

    public void anticipate(int tick) {
        windup = tick + 1;
        stanceChange = NEVER;
    }

    public void strike(int tick) {
        // Hold the contact pose through the packet's first client frame, even without a wind-up.
        impact = tick + 1;
        windup = NEVER;
        stanceChange = NEVER;
    }

    public void tick(int tick, double distance, float yawDelta, boolean combat, int elapsedPact) {
        if (combat != engaged) {
            engaged = combat;
            // A close-range first strike may arrive before its tracked target flag.
            // Do not resume a half-played draw after that strike has already recovered.
            stanceChange = combat && (tick - impact < 14 || tick - windup < LEAD) ? NEVER : tick;
        }
        if (pact && elapsedPact < 0) release = tick;
        pactAge = elapsedPact;
        pact = elapsedPact >= 0;

        if (distance > 1.5) distance = 0; // Teleport, not a stride.
        speed += .38f * ((float)distance - speed);
        oldMotion = motion;
        oldRun = run;
        motion = approach(motion, distance > .003 ? 1 : 0, .32f);
        run = approach(run, speed > (run > .5f ? .145f : .17f) ? 1 : 0, .25f);
        phase = (phase + advance) % 1;
        advance = distance / (WALK + ((pact ? FAST : RUN) - WALK) * run);

        yawSum = yawSum * .83f + yawDelta;
        if (motion > 0 || combat || Math.abs(yawDelta) > 100) {
            turn = NEVER;
            yawSum = 0;
        } else if (Math.abs(yawSum) > 34 && tick - turn > 24) {
            left = yawSum < 0;
            turn = tick;
            yawSum = 0;
        }
    }

    private static float approach(float a, float b, float step) {
        return a + Math.clamp(b - a, -step, step);
    }

    public float phase(float partial) { return (float)((phase + advance * partial) % 1); }
    public float movement(float partial) { return oldMotion + (motion - oldMotion) * partial; }
    public float running(float partial) { return oldRun + (run - oldRun) * partial; }
    public boolean pact() { return pact; }
    public boolean engaged() { return engaged; }

    /** Times are seconds on the original authored timelines. */
    public record Action(String clip, float seconds, float weight) {}

    private static float fade(float x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    public Action action(float age, float partial, int hurtTime, int deathTime, boolean dead) {
        if (dead) return new Action("death", (deathTime + partial) / 20, 1);
        float sinceHit = age - impact;
        float lead = age - windup;
        if (lead < LEAD + 4) {
            // If the target leaves reach, give up the raised guard without playing through contact.
            return new Action("attack", Math.clamp(lead, 0, LEAD - 1) / 20,
                    fade((lead + 1) / 2) * fade((LEAD + 4 - lead) / 4));
        }
        if (sinceHit < 20 - LEAD) {
            return new Action("attack", (LEAD + Math.max(0, sinceHit)) / 20, fade((14 - sinceHit) / 4));
        }
        if (hurtTime > 0) {
            float t = 10 - hurtTime + partial;
            return new Action("hurt", t / 20, fade((t + 1) / 2) * fade((10 - t) / 3));
        }
        if (pact && pactAge < 23) {
            float t = pactAge + partial;
            return new Action("pact_invoke", t / 20, fade((t + 1) / 3) * fade((23 - t) / 4));
        }
        if (!pact && age - release < 18) {
            float t = age - release;
            return new Action("pact_release", t / 20, fade((18 - t) / 4));
        }
        if (!pact && age - stanceChange < (engaged ? 25 : 30)) {
            float t = age - stanceChange;
            return new Action(engaged ? "combat_enter" : "combat_exit", t / 20,
                    fade((t + 1) / 4) * fade(((engaged ? 25 : 30) - t) / 5));
        }
        if (age - turn < 23) {
            return new Action(left ? "turn_left" : "turn_right", (age - turn) / 20, 1);
        }
        return null;
    }

    public float pactSeconds(float partial) {
        return Math.max(0, pactAge + partial - 23) / 20;
    }
}
