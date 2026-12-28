package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import net.minecraft.util.Mth;

/**
 * What a client shows of a planted egg, brought on by a tick at a time so that nothing it is told is seen as a jump: its day,
 * whether the place is right for it, whether its keeper is by and where, its heartbeat and its fire. Free of any drawing.
 */
public final class EggSigns {
    /** As told. */
    double day;
    boolean right, near;
    float front;
    int birth = -1;

    private final WyvernSpecies species;
    private boolean begun;
    private int age;
    private final double[] now = new double[6], was = new double[6];
    private static final int DAY = 0, LIVE = 1, NEAR = 2, FRONT = 3, PULSE = 4, BOIL = 5;

    EggSigns(WyvernSpecies species, int seed) {
        this.species = species;
        age = (seed & 1023) * 20;
    }
    void tick() {
        if (!begun) {
            begun = true;
            now[DAY] = day;
            now[LIVE] = right ? 1 : 0;
            now[NEAR] = near ? 1 : 0;
            now[FRONT] = front;
        }
        System.arraycopy(now, 0, was, 0, now.length);
        age++;
        if (birth >= 0) birth++;
        now[DAY] += Mth.clamp((birth >= 0 ? 3 : day) - now[DAY], -.05, .05);
        now[LIVE] = Mth.approach((float) now[LIVE], right || birth >= 0 ? 1 : 0, .04F);
        now[NEAR] = Mth.approach((float) now[NEAR], near ? 1 : 0, .04F);
        now[FRONT] += Math.IEEEremainder(front - now[FRONT], 2 * Math.PI) * .12;
        now[PULSE] += .05 / period(now[DAY], now[NEAR]);
        now[BOIL] += .05 * boils(now[DAY] / 3, birth / 20.0);
    }
    /** Told anew how far it has come: a little off is left as it is. */
    void born(int ticks) { if (ticks < 0 || birth < 0 || Math.abs(ticks - birth) > 10) birth = ticks; }

    /** Seconds from one heartbeat to the next. */
    public static double period(double day, double near) { return (3.4 - 1.7 * Math.clamp(day / 3, 0, 1)) * (day > 2 ? 1 - .18 * near : 1); }
    /** How fast its lava boils. */
    public static double boils(double grown, double birth) { return .7 + .3 * (birth < 0 ? Math.pow(Math.clamp(grown, 0, 1), .65) : 1 + .5 * EggBirth.span(birth, 0, EggBirth.opens(WyvernSpecies.SOLSTICE))); }

    private double at(int what, float partial) { return was[what] + (now[what] - was[what]) * partial; }
    /** Between being told and the first tick there is nothing to show. */
    public boolean ready() { return begun; }
    public double day(float partial) { return at(DAY, partial); }
    public double live(float partial) { return at(LIVE, partial); }
    public double near(float partial) { return at(NEAR, partial); }
    /** Which way its keeper is, in radians from south to east. */
    public double front(float partial) { return at(FRONT, partial); }
    public double pulse(float partial) { return at(PULSE, partial); }
    public double boil(float partial) { return at(BOIL, partial); }
    public double clock(float partial) { return (age + partial) / 20.0; }
    /** Seconds since it began to hatch, or -1. */
    public double birth(float partial) { return birth < 0 ? -1 : (birth + partial) / 20.0; }
    public WyvernSpecies species() { return species; }
}
