package dev.zsskayr.merlins_inferno.entity.wyvern;

/**
 * How long until a trip is over, as a navigator tells it: what one like this should make of the way, times the share of that which it
 * has made so far. That goes by how fast the place comes nearer and not by how fast one goes, so ways round, rests and slow
 * stretches are all in it. In between it runs as a clock does, and is only drawn little by little to what it should say.
 * Metres and seconds. Pure Java, no game state.
 */
public final class TripClock {
    /** Seconds that what is known of it counts for at the start; that a trip remembers of itself; that are "just now"; and that go on as just now. */
    private static final double BEGINS = 45, REMEMBERS = 120, LATELY = 6, SOON = 5;
    /** Seconds in which it is drawn to what it should say; nearer than that in a second is no way of travelling; the least a trip makes. */
    private static final double DRAWN = 3, LEAPS = 250, LEAST = 1;

    private double gained, over = BEGINS, lately = Double.NaN, left = Double.NaN, shown = -1, whole, should, time;

    /** {@code share}: what it made before of the pace it should make, 1 for one that is not known yet. */
    public TripClock(double share) { gained = share * BEGINS; }

    /**
     * So far from the place now. {@code rest}: what of that is to be travelled; {@code then}: seconds that it takes after that;
     * {@code goes}: what it should make as it goes now, and {@code will} on all the rest of the way.
     */
    public void tick(double left, double rest, double then, double goes, double will, double dt) {
        double came = this.left - left;
        this.left = left;
        if (Double.isNaN(lately)) lately = goes * share();
        if (Math.abs(came) > LEAPS * dt) shown = -1;
        else if (!Double.isNaN(came)) {
            whole += came;
            should += goes * dt;
            time += dt;
            double keeps = Math.exp(-dt / REMEMBERS);
            gained = gained * keeps + came / goes;
            over = over * keeps + dt;
            lately += (came / dt - lately) * (1 - Math.exp(-dt / LATELY));
        }
        double now = Math.max(0, lately), soon = now * SOON;
        double due = then + (rest <= soon ? rest / Math.max(LEAST, now) : SOON + (rest - soon) / Math.max(LEAST, will * share()));
        shown = shown < 0 ? due : Math.max(0, shown - dt + (due - shown) * (1 - Math.exp(-dt / DRAWN)));
    }
    /** On its way down: that takes what it takes, however near it is. */
    public void lands(double then, double dt) { shown = Math.max(0, (shown < 0 ? then : shown) - dt); }
    private double share() { return gained / over; }
    /** Led by hand it may have been going anywhere: as soon as it makes for the place, that is what counts. */
    public void led(double goes) { if (lately > goes * share()) gained = lately / goes * over; }

    /** Seconds until it is there. */
    public double left() { return Math.max(1, shown); }
    /** How fast the place comes nearer just now, in metres a second. */
    public double nears() { return Double.isNaN(lately) ? 0 : lately; }
    /** What it made of the whole trip, as a share of what it should have, or 0 when that was too short to tell. */
    public double made() { return time < 30 ? 0 : Math.max(0, whole / should); }
    /** What it makes of all the rest when it can only be hurried on for so many seconds. */
    public static double hurried(double fast, double usual, double lasts, double rest) {
        return rest <= fast * lasts ? fast : rest / (lasts + (rest - fast * lasts) / usual);
    }
}
