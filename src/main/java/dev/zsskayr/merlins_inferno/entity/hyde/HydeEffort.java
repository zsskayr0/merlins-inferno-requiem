package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.nbt.CompoundTag;

/** Tenths of a stamina point, in server ticks. Fatigue recovers independently of the reserve. */
public final class HydeEffort {
    /** Independent of coat. Every build can perform every manoeuvre. */
    public enum Build {
        LIGHTFOOTED(45, 210, 26, 40), POWERFUL(65, 150, 22, 60), BALANCED(55, 180, 24, 50);
        public final int pantBelow;
        public final int jumpCost, chargeCost;
        public final double sprintSpeed;
        Build(int jumpCost, int chargeCost, int blocksPerSecond, int pantBelow) {
            this.pantBelow = pantBelow * 10;
            this.jumpCost = jumpCost;
            this.chargeCost = chargeCost;
            this.sprintSpeed = blocksPerSecond / 20.0;
        }
    }
    public static final int CAPACITY = 1500, BITE = 65, CLIMB = 2, CLIMB_RUSH = 4, CHARGE_BURN = 6;
    private Build build = Build.BALANCED;
    private static final int WINDED = 70, RESUME = 300;
    private int stamina = CAPACITY;
    private int fatigue;
    private boolean recovering;
    private boolean pushed;
    private boolean road;

    /** On a road a sprint and a charge take half the breath. */
    public void road(boolean road) { this.road = road; }

    /** A trusting enough Hyde refuses its rider nothing for lack of breath: it goes on at zero and pays in health. */
    public void pushable(boolean pushable) { this.pushed = pushable; }
    /** Spent, and not willing to be driven past it. */
    public boolean winded() { return recovering && !pushed; }

    public int reserve() { return stamina; }
    public int fatigue() { return fatigue; }
    public boolean tired() { return recovering; }

    public boolean grip(boolean moving, int tick) {
        if (!pushed && (recovering || stamina == 0)) return false;
        if (moving) drain(CLIMB);
        else if ((tick & 1) == 0) drain(1);
        return true;
    }
    /** One tick of a held charge: three times what a sprint costs. */
    public void burn() { drain(road ? CHARGE_BURN / 2 : CHARGE_BURN); }
    /** The extra a climb sprint costs on top of the grip. */
    public void rush() { drain(CLIMB_RUSH); }
    public Build build() { return build; }
    public void initialize(Build build) { this.build = build; }

    public boolean spend(int cost) {
        if (cost <= 0 || !pushed && (recovering || stamina < cost)) return false;
        drain(cost);
        return true;
    }

    private void drain(int cost) {
        stamina = Math.max(0, stamina - cost);
        if (stamina == 0 && !recovering) {
            fatigue = WINDED;
            recovering = true;
        }
    }

    public void tick(boolean grounded, double speed, boolean sprint, boolean glide, boolean attacking) {
        if (!grounded) {
            if (glide) drain(1); // No forced canopy close over a ravine.
            return;
        }
        if (attacking) return;
        if ((pushed || !recovering) && sprint && speed > .35) {
            drain(road ? 1 : 2);
        } else if (speed < .35) {
            boolean resting = speed < .025;
            recover(resting ? 10 : 5, resting ? 2 : 1);
        }
    }

    /** Active paddling costs 1 point/s normally or 6 points/s at full speed. */
    public void swim(boolean fast, int tick) {
        if (fast) drain(3);
        else if ((tick & 1) == 0) drain(1);
    }

    /** One tenth every two ticks, or one stamina point per second. */
    public void restAfloat(int tick) {
        if ((tick & 1) == 0) recover(1, 1);
    }

    private void recover(int amount, int relief) {
        stamina = Math.min(CAPACITY, stamina + amount);
        fatigue = Math.max(0, fatigue - relief);
        if (fatigue == 0 && stamina >= RESUME) recovering = false;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Build", build.name());
        tag.putInt("Reserve", stamina);
        tag.putInt("Fatigue", fatigue);
        tag.putBoolean("Recovering", recovering);
        return tag;
    }

    public void load(CompoundTag tag) {
        try { build = Build.valueOf(tag.getString("Build")); }
        catch (IllegalArgumentException ignored) { build = Build.BALANCED; }
        stamina = tag.contains("Reserve", 99) ? Math.clamp(tag.getInt("Reserve"), 0, CAPACITY) : CAPACITY;
        fatigue = Math.clamp(tag.getInt("Fatigue"), 0, WINDED);
        recovering = fatigue > 0 || stamina == 0 || tag.getBoolean("Recovering") && stamina < RESUME;
    }
}
