package dev.zsskayr.merlins_inferno.client;

/** One timeline per ride. Inputs are snapshots, all times in milliseconds. */
final class MountMotion {
    final Meter health = new Meter(true), stamina = new Meter(false);
    final Action jump = new Action(), exit = new Action();
    float alpha, bond, intensity, stack;
    private int stage = -1;
    private long last = -1;

    static float unit(float x) { return Math.clamp(x, 0f, 1f); }

    private static float approach(float from, float to, float dt, float duration) {
        if (duration <= 0 || Math.abs(to - from) < .0001f) return to;
        return to + (from - to) * (float)Math.exp(-3 * dt / duration);
    }

    void update(long now, float strength, boolean riding, int friendship, float hp, float maxHp,
                int energy, int capacity, boolean tired, float leap, float dismount) {
        float dt = last < 0 ? 0 : Math.max(0, now - last);
        last = now;
        intensity = strength;
        alpha = strength == 0 ? (riding ? 1 : 0) : unit(alpha + dt / (riding ? 250 : -200));
        if (riding) {
            health.update(hp, maxHp, false, dt, strength);
            stamina.update(energy, capacity, tired, dt, strength);
            if (stage >= 0 && friendship > stage) bond = 1;
            stage = friendship;
        }
        bond = unit(bond - dt / 480);
        jump.update(riding ? leap : -1, false, dt, strength);
        exit.update(riding ? dismount : -1, !riding && exit.fill >= .85f, dt, strength);
        stack = jump.alpha;
    }

    static final class Meter {
        final boolean life;
        float fill, trail, recovery, damage, pulse, drained, fatigue, exhaustion, maxChange;
        private float previous = -1, limit, phase, critical, age, magnitude;
        private float lossAge = 1000, gainAge = 1000;
        private boolean tired;

        Meter(boolean life) { this.life = life; }

        void update(float value, float max, boolean exhausted, float dt, float strength) {
            float target = unit(value / Math.max(1, max));
            boolean resize = max != limit;
            age += dt;
            lossAge += dt;
            gainAge += dt;
            exhaustion = unit(exhaustion - dt / 280);
            maxChange = unit(maxChange - dt / 350);
            if (previous < 0 || strength == 0) {
                fill = recovery = trail = target;
                fatigue = exhausted ? 1 : 0;
                critical = phase = magnitude = exhaustion = maxChange = 0;
                lossAge = gainAge = 1000;
            } else if (resize) {
                maxChange = 1;
                recovery = trail = fill;
                lossAge = gainAge = 1000;
            } else if (value < previous) {
                if (life) {
                    magnitude = Math.max(damage, unit(.18f + (previous - value) * 3 / max));
                    age = 0;
                    trail = Math.max(fill, trail);
                }
                lossAge = 0;
                gainAge = 1000;
            } else if (value > previous) {
                if (gainAge > 280) recovery = fill;
                gainAge = 0;
            }
            if (previous >= 0 && exhausted && !tired && strength > 0) exhaustion = 1;
            tired = exhausted;
            previous = value;
            limit = max;
            fill = approach(fill, target, dt, (life && target < fill && maxChange == 0 ? 85 : 180) * strength);
            if (lossAge > 450) trail = fill;
            recovery = approach(recovery, fill, dt, 450 * strength);
            fatigue = approach(fatigue, exhausted ? 1 : 0, dt, 250 * strength);
            damage = magnitude * unit(1 - age / 120);
            drained = unit((fill - target) * 40);
            boolean low = target > 0 && target < (life ? .25f : .2f) && !exhausted;
            critical = approach(critical, low ? (target < .1f ? 1 : .55f) : 0, dt, 240);
            phase = (phase + dt / (life ? 1200 : target < .1f ? 600 : 800)) % 1;
            pulse = critical * (.5f - .5f * (float)Math.cos(phase * Math.PI * 2));
        }

        float ghost() { return unit((450 - lossAge) / 280); }
        float gleam() { return unit(1 - gainAge / 280); }
        int shake() { return magnitude >= .63f && age < 100 ? (age < 42 ? 1 : -1) : 0; }
    }

    static final class Action {
        float alpha, fill, flash;
        private float last = -1;

        boolean fullyCharged() { return last >= 1; }

        void update(float input, boolean completed, float dt, float strength) {
            flash = unit(flash - dt / 190);
            if (input >= 0) {
                if (input >= 1 && last < 1) flash = 1;
                alpha = strength == 0 ? 1 : unit(alpha + dt / 150);
                fill = input >= 1 ? 1 : approach(fill, input, dt, 70 * strength);
            } else {
                if (completed && last >= 0 && last < 1) flash = 1;
                alpha = strength == 0 ? 0 : unit(alpha - dt / 200);
                if (completed) fill = 1;
                else if (flash == 0) fill = approach(fill, 0, dt, 115 * strength);
                if (alpha == 0) fill = flash = 0;
            }
            last = input;
        }
    }
}
