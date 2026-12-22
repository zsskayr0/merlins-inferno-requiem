package dev.zsskayr.merlins_inferno.entity.cinder;

/** Heat is independent of health: a tail tip in lava cannot reset the clock. Server-authoritative. */
public final class CinderVitals {
    public static final int COLD_LIMIT = 600;
    public static final int DAMAGE_START = 400;
    public static final int SOAK_DELAY = 60;
    /** A quarter of the body in lava is enough to warm up. */
    public static final double WARM_FRACTION = .25;
    public static final int CHILL_RATE = 1;
    public static final int WARM_RATE = -4;
    private int coldTicks;
    private int soakedTicks;
    private int rate;

    public void tick(double immersedFraction, boolean fullySubmerged) {
        soakedTicks = fullySubmerged ? (soakedTicks >= SOAK_DELAY + 20 ? SOAK_DELAY + 1 : soakedTicks + 1) : 0;
        rate = immersedFraction >= WARM_FRACTION ? WARM_RATE : CHILL_RATE;
        coldTicks = clamp(coldTicks + rate);
    }

    public int coldTicks() { return coldTicks; }
    public int soakedTicks() { return soakedTicks; }
    /** Cold change applied on the last tick; the client extrapolates with it. */
    public int rate() { return rate; }
    public boolean shouldHeal() { return soakedTicks >= SOAK_DELAY && soakedTicks % 20 == 0; }
    public boolean shouldFreezeDamage() { return coldTicks >= DAMAGE_START && coldTicks % 20 == 0; }
    public boolean isTerminal() { return coldTicks >= COLD_LIMIT; }
    public float damageMultiplier() { return damageMultiplier(coldTicks); }
    public static float damageMultiplier(double cold) { return 1.0F - 0.7F * (float)cold / COLD_LIMIT; }
    public void restore(int cold, int soak) {
        coldTicks = clamp(cold);
        // Loading never grants a free healing tick; full immersion is rechecked.
        soakedTicks = Math.max(0, Math.min(1200, soak));
        rate = 0;
    }
    static int clamp(int cold) { return Math.max(0, Math.min(COLD_LIMIT, cold)); }

    /**
     * What the client needs to draw the cold smoothly without a packet every tick: the value at a
     * game time and the per-tick rate since. Cold is linear between immersion changes, so the server
     * only republishes when its real value leaves this line.
     */
    public record ColdLine(int anchor, long anchorTime, int rate) {
        public static final ColdLine ZERO = new ColdLine(0, 0, 0);
        public double at(long gameTime, float partialTick) {
            double cold = anchor + rate * (gameTime - anchorTime + (double)partialTick);
            return Math.max(0, Math.min(COLD_LIMIT, cold));
        }
        public boolean predicts(long gameTime, int cold, int currentRate) {
            return currentRate == rate && (int)Math.round(at(gameTime, 0)) == cold;
        }
    }
}
