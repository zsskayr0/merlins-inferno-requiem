package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.nbt.CompoundTag;

/**
 * Tenths of a stamina point, in server ticks. Fatigue recovers independently of the reserve. What an effort costs and how
 * fast breath comes back are this Hyde's own, from its traits ({@link HydeTuning}); the health owed for working past
 * empty is the species' and no trait touches it.
 */
public final class HydeEffort {
    /** The species' reserve; an individual's is {@link #capacity()}. */
    public static final int CAPACITY = 2000, BITE = 65, CLIMB = 2, CLIMB_RUSH = 4, SPRINT = 1, CHARGE_BURN = 2, LOW_BURN = 1;
    /** Breath back a tick at a run: slow, but a run is not dead time. */
    private static final double RUN_REST = 1.5;
    /** The species' reserve when a save did not yet say what it was measured against. */
    private static final int OLD_CAPACITY = 1500;
    private HydeTuning tuning = HydeTuning.BASE;
    private static final int WINDED = 70, RESUME = 300;
    private int stamina = CAPACITY;
    /** Age's share of the traits' reserve (HydeGrowth): 1 for the reference adult. */
    private double ageFactor = 1;
    private int fatigue;
    private boolean recovering;
    private boolean pushed;
    private boolean road;
    /** Fractions of a tenth carried between ticks, so a 10% saving is exactly 10% over time. */
    private double drainCarry, recoverCarry;
    /** Health owed for working past an empty reserve, and for how long that has been going on. */
    private float owed;
    private int overdrawn, working;
    /** Health per tick at the start of an overdraw; a one-off effort costs {@code BURST} at once. */
    private static final float CHARGE_HURT = .2F, LOW_HURT = .1F, SPRINT_HURT = .1F, FAST_SWIM_HURT = .075F, SWIM_HURT = .04F,
            CLIMB_HURT = .075F, RUSH_HURT = .075F, HANG_HURT = .025F, BURST = 2;
    /** Ticks of overdraw that add once more the starting rate, and the ceiling: four times, after 15 seconds. */
    private static final int DOUBLES_AT = 100, WORST_AT = 300;

    private void owe(float health) {
        owed += health * (1 + overdrawn / (float)DOUBLES_AT);
        working = 4; // bridges the efforts that are only counted every other tick
    }
    /** Once a tick: the toll climbs while the overdraw goes on and is forgotten as slowly as it built. */
    public void settle() {
        if (working > 0) {
            working--;
            overdrawn = Math.min(WORST_AT, overdrawn + 1);
        } else if (overdrawn > 0) overdrawn--;
    }
    /** The health owed since the last call. */
    public float collect() {
        float due = owed;
        owed = 0;
        return due;
    }

    /** On a road a sprint and a charge take half the breath. */
    public void road(boolean road) { this.road = road; }

    /** A trusting enough Hyde refuses its rider nothing for lack of breath: it goes on at zero and pays in health. */
    public void pushable(boolean pushable) { this.pushed = pushable; }
    /** Spent, and not willing to be driven past it. */
    public boolean winded() { return recovering && !pushed; }

    public int reserve() { return stamina; }
    /** What the traits give, scaled by age. */
    public int capacity() { return Math.max(10, (int)Math.round(tuning.capacity() * ageFactor)); }
    /** A new age factor keeps the share of breath it had, as a new set of traits does: growing neither refills nor drains. */
    public void ageFactor(double factor) {
        int before = capacity();
        ageFactor = Math.max(.01, factor);
        if (before != capacity()) stamina = Math.clamp(Math.round(stamina * (float)capacity() / before), 0, capacity());
    }
    public double ageFactor() { return ageFactor; }
    /** Breath enough to go on again after being spent: a fifth of what it holds, at most the adult's. */
    private int resume() { return Math.min(RESUME, capacity() / 5); }
    public int fatigue() { return fatigue; }
    public boolean tired() { return recovering; }

    public boolean grip(boolean moving, int tick) {
        if (!pushed && (recovering || stamina == 0)) return false;
        if (moving) drain(CLIMB * tuning.climb(), CLIMB_HURT);
        else if ((tick & 1) == 0) drain(tuning.climb(), HANG_HURT * 2);
        return true;
    }
    /** One tick of a held charge: twice what a sprint costs. */
    public void burn() {
        drain(CHARGE_BURN * tuning.chargeBurn() * (road ? .5 : 1), road ? CHARGE_HURT / 2 : CHARGE_HURT);
    }
    /** One tick of burning low: half of that. */
    public void smoulder() {
        drain(LOW_BURN * tuning.chargeBurn() * (road ? .5 : 1), road ? LOW_HURT / 2 : LOW_HURT);
    }
    /** Whether what it is doing just now is paid in health. */
    public boolean bleeding() { return working > 0 && stamina == 0; }
    /** The extra a climb sprint costs on top of the grip. */
    public void rush() { drain(CLIMB_RUSH * tuning.climb(), RUSH_HURT); }
    public HydeTuning tuning() { return tuning; }
    /** A tap costs two fifths of a full bound. */
    public int jumpCost(float charge) { return Math.round(tuning.jumpCost() * (.4F + .6F * charge)); }
    public int chargeCost() { return tuning.chargeCost(); }

    /** A new set of numbers keeps the share of breath it had. */
    public void initialize(HydeTuning next) {
        int before = capacity();
        tuning = next;
        if (before != capacity()) stamina = Math.clamp(Math.round(stamina * (float)capacity() / before), 0, capacity());
    }

    public boolean spend(int cost) {
        if (cost <= 0 || !pushed && (recovering || stamina < cost)) return false;
        drain(cost, BURST);
        return true;
    }

    private void drain(double cost, float hurt) {
        drainCarry += cost;
        int whole = (int)drainCarry;
        drainCarry -= whole;
        // Past empty every working tick is owed, a cheap one included.
        if (stamina < Math.max(1, whole)) owe(hurt);
        stamina = Math.max(0, stamina - whole);
        if (stamina == 0 && !recovering) {
            fatigue = WINDED;
            recovering = true;
        }
    }

    /** In the air it neither spends nor recovers: a glide is free. */
    public void tick(boolean grounded, double speed, boolean sprint, boolean attacking) {
        if (!grounded || attacking) return;
        if ((pushed || !recovering) && sprint && speed > .35) {
            drain(SPRINT * (road ? .5 : 1) * tuning.locomotion(), road ? SPRINT_HURT / 2 : SPRINT_HURT);
        } else if (speed < .35) {
            boolean resting = speed < .025;
            recover(resting ? 10 : 5, resting ? 2 : 1);
        } else recover(RUN_REST, 1);
    }

    /** Active paddling costs 1 point/s normally or 6 points/s at full speed. */
    public void swim(boolean fast, int tick) {
        if (fast) drain(3 * tuning.locomotion(), FAST_SWIM_HURT);
        else if ((tick & 1) == 0) drain(tuning.locomotion(), SWIM_HURT * 2);
    }

    /** One tenth every two ticks, or one stamina point per second. */
    public void restAfloat(int tick) {
        if ((tick & 1) == 0) recover(1, 1);
    }

    private void recover(double amount, int relief) {
        recoverCarry += amount * tuning.recovery();
        int whole = (int)recoverCarry;
        recoverCarry -= whole;
        stamina = Math.min(capacity(), stamina + whole);
        fatigue = Math.max(0, fatigue - relief);
        if (fatigue == 0 && stamina >= resume()) recovering = false;
    }

    /** So much breath and no tiredness, in tenths: the Beast Editor's. */
    public void fill(int tenths) {
        stamina = Math.clamp(tenths, 0, capacity());
        fatigue = 0;
        recovering = stamina == 0;
        drainCarry = recoverCarry = 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Reserve", stamina);
        tag.putInt("Capacity", capacity());
        tag.putInt("Fatigue", fatigue);
        tag.putBoolean("Recovering", recovering);
        return tag;
    }

    /** The build an old save carried, read once to migrate it to traits; blank otherwise. */
    public static String legacyBuild(CompoundTag tag) { return tag.getString("Build"); }

    /** Load after {@link #initialize}: a reserve saved against another capacity keeps its share. */
    public void load(CompoundTag tag) {
        int saved = tag.contains("Capacity", 99) ? Math.max(1, tag.getInt("Capacity")) : OLD_CAPACITY;
        int raw = tag.contains("Reserve", 99) ? tag.getInt("Reserve") : saved;
        stamina = Math.clamp(Math.round(Math.clamp(raw, 0, saved) * (float)capacity() / saved), 0, capacity());
        fatigue = Math.clamp(tag.getInt("Fatigue"), 0, WINDED);
        recovering = fatigue > 0 || stamina == 0 || tag.getBoolean("Recovering") && stamina < resume();
        drainCarry = recoverCarry = 0;
    }
}
