package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import net.minecraft.nbt.CompoundTag;

/**
 * How sore it is where its owner took a scale, a scute or a tuft off it. Each leaves it one sorer, and that wears off with
 * time: one now and then is let pass, one too soon costs the bond, and past so many it lets nobody near it with the shears.
 *
 * <p>Time is what its owner has played, as in {@link CreatureBond}.
 */
public final class Plucking {
    /** Ticks for one to heal, for the mildest and for the most aggressive: 20 and 40 minutes. */
    static final int SOONEST = 24000, LATEST = 48000;
    /** Points of the bond it costs, for each it is still sore from. */
    static final double COSTS = 2;
    /** As sore as it will ever be let. */
    static final double MOST = 3;
    /** The last of it, that is not felt. */
    private static final double HEALED = .02;

    private double sore;
    private long at;

    /** Whether one more can be had of it at all. */
    public boolean lets(Temperament nature, long now) { return sore(nature, now) <= MOST - 1; }
    /** One more is taken. Gives back what it costs the bond: nothing when it was not sore. */
    public double take(Temperament nature, long now) {
        double was = sore(nature, now);
        sore = was + 1;
        at = now;
        return was * COSTS;
    }
    double sore(Temperament nature, long now) {
        double left = sore - Math.max(0, now - at) / (SOONEST + (LATEST - SOONEST) * nature.now(Scale.AGGRESSION) / 100);
        return left < HEALED ? 0 : left;
    }
    /** Another owner, whose time is another. */
    void forget() {
        sore = 0;
        at = 0;
    }

    void save(CompoundTag tag) {
        if (sore <= 0) return;
        tag.putDouble("PluckedSore", sore);
        tag.putLong("PluckedAt", at);
    }
    void load(CompoundTag tag) {
        sore = Math.clamp(tag.getDouble("PluckedSore"), 0, MOST);
        at = tag.getLong("PluckedAt");
    }
}
