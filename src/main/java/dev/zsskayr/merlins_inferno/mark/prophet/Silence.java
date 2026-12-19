package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * The Silence of El, free of the game. A transgression against El's faithful silences the bearer for
 * {@link ProphetSettings#silenceBaseTicks}; another within {@link ProphetSettings#silenceStreakTicks} of the last adds
 * {@link ProphetSettings#silenceStepTicks}, up to {@link ProphetSettings#silenceMaxTicks}.
 * <p>
 * The time left counts down only while the player is in the world ({@link #tickDown}), so waiting it out logged off does not
 * work; it is saved with the player and kept through death, and it belongs to the player, not to the Mark.
 */
public final class Silence {
    public static final long NEVER = Long.MIN_VALUE;

    private int remainingTicks;
    private long lastTransgressionAt;
    private int streak;

    public Silence(int remainingTicks, long lastTransgressionAt, int streak) {
        this.remainingTicks = Math.max(0, remainingTicks);
        this.lastTransgressionAt = lastTransgressionAt;
        this.streak = Math.max(0, streak);
    }

    /** A transgression at {@code now}. Returns the Silence it set. */
    public int transgress(long now, ProphetSettings s) {
        boolean repeated = this.lastTransgressionAt != NEVER && this.streak > 0 && now - this.lastTransgressionAt <= s.silenceStreakTicks();
        this.streak = repeated ? this.streak + 1 : 1;
        this.lastTransgressionAt = now;
        int duration = duration(this.streak, s);
        this.remainingTicks = Math.max(this.remainingTicks, duration);
        return duration;
    }

    /** How long the {@code streak}-th transgression in a row silences. */
    public static int duration(int streak, ProphetSettings s) {
        long ticks = s.silenceBaseTicks() + (long) s.silenceStepTicks() * Math.max(0, streak - 1);
        return (int) Math.min(s.silenceMaxTicks(), ticks);
    }

    /** {@code ticks} spent in the world. */
    public void tickDown(int ticks) {
        this.remainingTicks = Math.max(0, this.remainingTicks - Math.max(0, ticks));
    }

    public boolean active() {
        return this.remainingTicks > 0;
    }

    public int remainingTicks() {
        return this.remainingTicks;
    }

    public long lastTransgressionAt() {
        return this.lastTransgressionAt;
    }

    public int streak() {
        return this.streak;
    }
}
