package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;

/** One timeline per ride. Inputs are snapshots, all times in milliseconds. */
final class MountMotion {
    final Meter health = new Meter(true), stamina = new Meter(false);
    final Action jump = new Action(), charge = new Action(), fire = new Action(), trip = new Action(), let = new Action(), exit = new Action(), rested = new Action();
    /** The actions whose ribbons are out, the newest first: it comes in at the top and pushes the others down. */
    final List<Action> ribbons = new ArrayList<>();
    float bond, intensity;
    /** That what had to rest can be used again; to be told before each update. */
    float again = -1;
    /** The slip that tells how fast it flies; it has to be told before each update, or it goes back in. */
    final SpeedGauge.State gauge = new SpeedGauge.State();
    /** On the journey's ribbon: how far its words have given way to the hand on the reins, and how full the hold has it. */
    float reins, grip;
    private float firm;
    /** The entrance: the page slides in, its two sheets are squared up, the banner drops, the pack's slips follow. */
    static final float SLIDE_MS = 380, SETTLE_AT = 320, SETTLE_MS = 300, BANNER_AT = 540, BANNER_MS = 380,
            CARD_AT = 700, CARD_STEP_MS = 60, CARD_MS = 300, ENTRANCE_MS = CARD_AT + 3 * CARD_STEP_MS + CARD_MS;
    /** Leaving is the entrance run backwards, a little faster. */
    private static final float LEAVE = 1.5f;
    /** A new ribbon waits until those under it have all but cleared the top. */
    private static final float CLEARED = .85f, ROOM_MS = 180;
    private float time;
    private int stage = -1;
    private long last = -1;

    /** How long its emblem takes to be hatched when it goes out of sight, and to be itself again. */
    static final float VEILS = 300;
    private float veil;
    private long veiledAt = -1;
    /** How much of its emblem is only hatching by now, eased. */
    float veil() { return veil * veil * (3 - 2 * veil); }
    /** One that is already out of sight when it is mounted has it so from the start. */
    void veil(long now, boolean unseen, float strength) {
        float to = unseen ? 1 : 0, step = Math.min(250, now - veiledAt) / VEILS;
        veil = veiledAt < 0 || strength == 0 ? to : unit(veil + (unseen ? step : -step) / strength);
        veiledAt = now;
    }

    static float unit(float x) { return Math.clamp(x, 0f, 1f); }

    float slide() { return span(0, SLIDE_MS); }
    float settle() { return span(SETTLE_AT, SETTLE_MS); }
    float banner() { return span(BANNER_AT, BANNER_MS); }
    float card(int index) { return span(CARD_AT + Math.min(index, 3) * CARD_STEP_MS, CARD_MS); }
    /** Anything at all on the screen. */
    boolean visible() { return time > 0; }
    /** The page is in place and squared up: only then do ribbons come out of it. */
    boolean ready() { return time >= SETTLE_AT + SETTLE_MS; }
    private float span(float at, float length) { return unit((time - at) / length); }

    /** How many ribbons down from the top this one lies; between two while it is being moved. */
    float row(Action action) {
        float row = 0;
        for (Action above : ribbons) {
            if (above == action) break;
            row += above.room * above.room * (3 - 2 * above.room);
        }
        return row;
    }

    static float approach(float from, float to, float dt, float duration) {
        if (duration <= 0 || Math.abs(to - from) < .0001f) return to;
        return to + (from - to) * (float)Math.exp(-3 * dt / duration);
    }

    void update(long now, float strength, boolean riding, int friendship, float hp, float maxHp,
                int energy, int capacity, boolean tired, float leap, float dismount) {
        update(now, strength, riding, friendship, hp, maxHp, energy, capacity, tired, leap, -1, dismount);
    }

    void update(long now, float strength, boolean riding, int friendship, float hp, float maxHp,
                int energy, int capacity, boolean tired, float leap, float run, float dismount) {
        update(now, strength, riding, friendship, hp, maxHp, energy, capacity, tired, leap, run, -1, -1, -1, dismount);
    }

    void update(long now, float strength, boolean riding, int friendship, float hp, float maxHp,
                int energy, int capacity, boolean tired, float leap, float run, float blow, float journey, float leave, float dismount) {
        float dt = last < 0 ? 0 : Math.max(0, now - last);
        last = now;
        intensity = strength;
        // A stutter must not swallow the entrance. The ribbons slide in before the rest goes.
        float step = strength == 0 ? ENTRANCE_MS : Math.min(dt, 100) / strength;
        if (riding) time = Math.min(ENTRANCE_MS, time + step);
        else if (strength == 0 || ribbons.isEmpty() && gauge.out == 0) time = Math.max(0, time - step * LEAVE);
        boolean open = riding && ready();
        if (riding) {
            health.update(hp, maxHp, false, dt, strength);
            stamina.update(energy, capacity, tired, dt, strength);
            if (stage >= 0 && friendship > stage) bond = 1;
            stage = friendship;
        }
        bond = unit(bond - dt / 480);
        gauge.update(open, dt, strength);
        ribbon(jump, open ? leap : -1, false, dt, strength);
        ribbon(charge, open ? run : -1, false, dt, strength);
        ribbon(fire, open ? blow : -1, false, dt, strength);
        ribbon(rested, open ? again : -1, false, dt, strength);
        ribbon(trip, open ? journey : -1, false, dt, strength);
        boolean way = open && journey >= 0;
        takeReins(way ? leave : -1, dt, strength);
        // With no journey's ribbon to tell it on, the hold that ends a cruise has one of its own.
        ribbon(let, open && !way ? leave : -1, false, dt, strength);
        ribbon(exit, open ? dismount : -1, !riding && exit.fill >= .85f, dt, strength);
    }

    /** The hold fills the journey's ribbon; done, it stays full for a moment before the way ahead comes back. */
    private void takeReins(float hold, float dt, float strength) {
        if (hold >= 1 && firm == 0) trip.flash = 1;
        firm = hold >= 1 ? 200 : Math.max(0, firm - dt);
        boolean held = hold >= 0 || firm > 0;
        reins = strength == 0 ? held ? 1 : 0 : unit(reins + (held ? dt / 100 : -dt / 140) / strength);
        if (held) grip = firm > 0 ? 1 : approach(grip, hold, dt, 70 * strength);
        else if (reins == 0) grip = 0;
    }

    private void ribbon(Action a, float input, boolean completed, float dt, float strength) {
        int at = ribbons.indexOf(a);
        // Called again while it leaves from under another: it goes first, then comes back at the top.
        if (at > 0 && !a.called() && a != let) input = -1;
        // the hold that ends a cruise hangs under any other, at once: it is over too soon to wait for room
        if (at < 0 && input >= 0 && a == let) {
            a.room = 1;
            ribbons.add(a);
        } else if (at < 0 && input >= 0) {
            a.room = ribbons.isEmpty() ? 1 : 0;
            ribbons.add(0, a);
        }
        float move = strength == 0 ? 1 : dt / (ROOM_MS * strength);
        if (input >= 0) a.room = unit(a.room + move);
        a.update(input, completed, a.room >= CLEARED, dt, strength);
        if (input < 0 && a.alpha < .25f) a.room = unit(a.room - move);
        if (input < 0 && a.alpha == 0 && (a.room == 0 || ribbons.isEmpty() || ribbons.get(ribbons.size() - 1) == a)) {
            a.room = 0;
            ribbons.remove(a);
        }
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
        /** How far it is out, and how much of its row it holds. */
        float alpha, room, fill, flash;
        private float last = -1;

        boolean fullyCharged() { return last >= 1; }
        boolean called() { return last >= 0; }

        void update(float input, boolean completed, boolean clear, float dt, float strength) {
            flash = unit(flash - dt / 190);
            if (input >= 0) {
                if (input >= 1 && last < 1) flash = 1;
                alpha = strength == 0 ? 1 : clear ? unit(alpha + dt / 260) : alpha;
                fill = input >= 1 ? 1 : approach(fill, input, dt, 70 * strength);
            } else {
                if (completed && last >= 0 && last < 1) flash = 1;
                alpha = strength == 0 ? 0 : unit(alpha - dt / 220);
                if (completed) fill = 1;
                else if (flash == 0) fill = approach(fill, 0, dt, 115 * strength);
                if (alpha == 0) fill = flash = 0;
            }
            last = input;
        }
    }
}
