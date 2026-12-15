package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * A Hyde's hunger and its own slow healing. Neither one punishes: hunger only makes it look for food, and healing
 * goes on at any hunger. Server-side and pure, so the numbers can be tested without a world; the entity tells it what
 * the Hyde is doing and where it stands, and heals by what {@link #tick} returns.
 *
 * <p>Healing waits until the Hyde has gone {@link #REGEN_DELAY} ticks without taking or dealing a blow, biting,
 * charging or chasing something it means to fight. Merely having a monster nearby is not a fight. The rate is per point
 * of the adult reference (130 health), so a bigger or smaller Hyde takes the same time to heal fully; lava doubles it and
 * Soul Lava triples it, never both. Traits come in once, through the entity's own heal (HEALING, Resilient).</p>
 */
public final class HydeVitals {
    public static final double MAX_HUNGER = 100, HUNT_BELOW = 40, SATED_AT = 70;
    /** Hunger points a tick at the walking rate: one point a minute. */
    public static final double DRAIN = 1 / 1200.0;
    /** Twenty seconds clear of any fight before healing starts. */
    public static final int REGEN_DELAY = 400;
    /** The adult maximum the base rates are written for. */
    public static final float REFERENCE_HEALTH = 130;
    public static final String TAG = "HydeVitals";

    /** Where it stands; the best one it touches counts, never two at once. */
    public enum Ground {
        NORMAL(300), LAVA(150), SOUL_LAVA(100);
        /** Ticks for one point of health at the adult reference. */
        public final int ticksPerPoint;
        Ground(int ticksPerPoint) { this.ticksPerPoint = ticksPerPoint; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** What it is doing, for the hunger it burns. */
    public enum Activity {
        REST(.25), IDLE(.5), WALK(1), SPRINT(1.5), CLIMB(1.5), GLIDE(1), COMBAT(2), CHARGE(3);
        public final double rate;
        Activity(double rate) { this.rate = rate; }
        public boolean fighting() { return this == COMBAT || this == CHARGE; }
    }

    /** How full it is, for its own decisions; never shown as text. */
    public enum Condition {
        SATIATED, SATISFIED, HUNGRY, VERY_HUNGRY;
        public static Condition of(double hunger) {
            return hunger >= 80 ? SATIATED : hunger >= 50 ? SATISFIED : hunger >= 25 ? HUNGRY : VERY_HUNGRY;
        }
    }

    private double hunger = 80;
    private boolean allowHunting;
    private int calm = REGEN_DELAY;
    private double carry;

    public double hunger() { return hunger; }
    public void hunger(double value) { hunger = Mth.clamp(value, 0, MAX_HUNGER); }
    public Condition condition() { return Condition.of(hunger); }
    /** Low enough to go looking for food. */
    public boolean hungry() { return hunger < HUNT_BELOW; }
    /** Full enough to stop hunting; a hand may still feed it up to the brim. */
    public boolean sated() { return hunger >= SATED_AT; }
    public boolean full() { return hunger >= MAX_HUNGER - 1e-6; }

    /** The owner's switch; a wild Hyde hunts whatever it says. Off when tamed. */
    public boolean allowHunting() { return allowHunting; }
    public void allowHunting(boolean allow) { allowHunting = allow; }

    /** Something hit it, it hit something, it charged or it went for a target: healing waits again. */
    public void combat() {
        calm = 0;
        carry = 0;
    }
    public boolean calm() { return calm >= REGEN_DELAY; }
    public int calmTicks() { return calm; }

    /** A piece of food: what it adds, never past full. */
    public double feed(int points) {
        double before = hunger;
        hunger(hunger + Math.max(0, points));
        return hunger - before;
    }

    /**
     * One tick of life. Burns hunger for the activity (scaled by body size: a cub eats less) and returns the whole points
     * of health to heal now, before traits. Fighting activities reset the calm on their own.
     */
    public int tick(Activity activity, Ground ground, float health, float maxHealth, double size) {
        hunger(hunger - DRAIN * activity.rate * Mth.clamp(size, .5, 1.2));
        if (activity.fighting()) combat();
        else if (calm < REGEN_DELAY) calm++;
        if (!calm() || health >= maxHealth || maxHealth <= 0) {
            carry = 0;
            return 0;
        }
        carry += (double) maxHealth / REFERENCE_HEALTH / ground.ticksPerPoint;
        // A whole point once the fractions add up, rounding error and all.
        if (carry < 1 - 1e-9) return 0;
        int whole = (int) (carry + 1e-9);
        carry = Math.max(0, carry - whole);
        return whole;
    }

    /** Health a second, before traits, for display and tests. */
    public static double perSecond(Ground ground, float maxHealth) {
        return 20.0 * maxHealth / REFERENCE_HEALTH / ground.ticksPerPoint;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Hunger", hunger);
        tag.putBoolean("AllowHunting", allowHunting);
        tag.putInt("Calm", calm);
        return tag;
    }

    /** A save without vitals keeps what the instance started with. */
    public void load(CompoundTag tag) {
        if (tag.contains("Hunger", 99)) hunger(tag.getDouble("Hunger"));
        allowHunting = tag.getBoolean("AllowHunting");
        calm = tag.contains("Calm", 99) ? Mth.clamp(tag.getInt("Calm"), 0, REGEN_DELAY) : REGEN_DELAY;
        carry = 0;
    }
}
