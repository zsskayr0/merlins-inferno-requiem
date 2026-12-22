package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

/**
 * Gevri'el's authored actions. Every number is written as the handoff's server tick (20 per second) from the action's tick
 * zero, both ends inclusive, and played {@link GevrielTempo#TEMPO} times faster. {@link #decide} ends the global recovery; {@link #cooldown} runs from tick zero.
 * Ranges are horizontal blocks: centre to centre, except {@link #PALM} and {@link #STEP}, which measure the gap between the
 * two hitboxes.
 */
public enum GevrielAction {
    /** Verbo da Luz: a held beam from the left palm. */
    BEAM(7, 32, 38, 104, 150, 18, true),
    /** Corte do Édito: a blade of light along the ground that passes through walls and up to three bodies. */
    BLADE(4, 28, 24, 80, 90, 28, true),
    /** Selo do Mensageiro: an open palm at chest height. */
    PALM(0, 3, 10, 32, 40, 22, true),
    /** Descida do Juízo: a short rise and a descent onto a marked disc. */
    DESCENT(4, 12, 13, 42, 90, 30, true),
    /** Passo oblíquo: a sidestep that opens space. Never damages, never grants invulnerability. */
    STEP(0, 3, 0, 28, 100, 0, false),
    /** The wing and halo announcing the second phase, once, at half health. */
    PHASE_SHIFT(0, Double.MAX_VALUE, 0, 60, 0, 0, false);

    public final double minRange, maxRange;
    public final int lock, decide, cooldown;
    public final float damage;
    public final boolean offensive;

    GevrielAction(double minRange, double maxRange, int lock, int decide, int cooldown, float damage, boolean offensive) {
        this.minRange = minRange;
        this.maxRange = maxRange;
        this.lock = GevrielTempo.at(lock);
        this.decide = GevrielTempo.at(decide);
        this.cooldown = GevrielTempo.at(cooldown);
        this.damage = damage;
        this.offensive = offensive;
    }

    private static final GevrielAction[] VALUES = values();

    public static GevrielAction byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : null;
    }

    public boolean inRange(double distance) {
        return distance >= minRange && distance <= maxRange;
    }
}
