package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * How much punishment the body shrugs off before it is staggered. Blows wear it down; left alone it comes back. Each
 * break makes the next one harder, so a stagger is a reward for pressing well and never a loop.
 */
public final class Poise {
    public static final double BASE = 100, STEP = 20, CEILING = 180;
    /** What one blow takes: a flat part, a share of its damage, and no more than {@link #MAX_BLOW}. */
    public static final double FLAT = 6, SHARE = .25, MAX_BLOW = 30;
    public static final int REST_TICKS = 60;
    public static final double REGEN_PER_TICK = 4.0 / 20;

    private double capacity = BASE, value = BASE;
    private long lastStruck = Long.MIN_VALUE;
    private boolean banked;

    public static double blow(double damage) {
        return Math.min(MAX_BLOW, FLAT + SHARE * Math.max(0, damage));
    }

    /**
     * Takes {@code amount} of poise.
     *
     * @param armoured the body cannot be staggered right now: a break is kept for later ({@link #claimBanked})
     * @return whether the body is staggered now
     */
    public boolean strike(double amount, long now, boolean armoured) {
        lastStruck = now;
        value -= amount;
        if (value > 0) return false;
        value = 0;
        if (armoured) {
            banked = true;
            return false;
        }
        return true;
    }

    /** A break earned behind armour, taken when the armour ends. */
    public boolean claimBanked() {
        boolean was = banked;
        banked = false;
        return was;
    }

    /** The stagger has begun: poise is whole again and the next break asks for more. */
    public void broke() {
        capacity = Math.min(CEILING, capacity + STEP);
        value = capacity;
        banked = false;
    }

    public void tick(long now) {
        if (value < capacity && now - lastStruck >= REST_TICKS) value = Math.min(capacity, value + REGEN_PER_TICK);
    }

    public double value() {
        return value;
    }

    public double capacity() {
        return capacity;
    }

    public void set(double amount) {
        value = Math.clamp(amount, 0, capacity);
    }
}
