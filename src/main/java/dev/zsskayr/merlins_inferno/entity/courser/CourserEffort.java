package dev.zsskayr.merlins_inferno.entity.courser;

import net.minecraft.nbt.CompoundTag;

/**
 * A Courser's breath, in tenths of a stamina point. A run costs a little of it and a sprint a lot; a trot gives some back, and grazing or
 * lying down most. Out of it, it goes down on all fours and does no more than walk until it has a quarter back: nobody drives it past that.
 */
public final class CourserEffort {
    private CourserTuning tuning = CourserTuning.BASE;
    private int stamina = CourserTuning.STAMINA, fatigue;
    private boolean recovering;
    private double drained, gained;

    public CourserTuning tuning() { return tuning; }
    public int reserve() { return stamina; }
    public int capacity() { return Math.max(10, tuning.capacity()); }
    public double share() { return stamina / (double) capacity(); }
    public boolean tired() { return recovering; }
    private int resume() { return capacity() / 4; }

    /** A new set of numbers keeps the share of breath it had. */
    public void initialize(CourserTuning next) {
        int before = capacity();
        tuning = next;
        if (before != capacity()) stamina = Math.clamp(Math.round(stamina * (float) capacity() / before), 0, capacity());
    }
    /** One effort, all at once: a leap, a blow. */
    public boolean spend(double cost) {
        if (recovering || stamina < cost) return false;
        take(cost);
        return true;
    }
    private void take(double cost) {
        drained += cost;
        int whole = (int) drained;
        drained -= whole;
        stamina = Math.max(0, stamina - whole);
        if (stamina == 0 && !recovering) {
            fatigue = CourserTuning.WINDED_TICKS;
            recovering = true;
        }
    }
    /** One tick of going about, at so many blocks of it. */
    public void tick(double pace, boolean swims, boolean lies) {
        double cost = swims ? pace > CourserTuning.SWIM * 1.1 ? CourserTuning.SWIM_COST : 0
                : pace > tuning.run() * 1.04 ? CourserTuning.SPRINT_COST : pace > tuning.trot() * 1.3 ? CourserTuning.RUN_COST : 0;
        if (cost > 0) {
            if (!recovering) take(cost * tuning.locomotion());
            return;
        }
        gained += (pace < .01 ? CourserTuning.REST_RECOVERY * (lies ? 1.5 : 1) : pace < tuning.walk() * 1.2 ? CourserTuning.EASY_RECOVERY : CourserTuning.TROT_RECOVERY) * tuning.recovery();
        int whole = (int) gained;
        gained -= whole;
        stamina = Math.min(capacity(), stamina + whole);
        fatigue = Math.max(0, fatigue - (pace < .01 ? 2 : 1));
        if (fatigue == 0 && stamina >= resume()) recovering = false;
    }
    /** So much breath and no tiredness, in tenths: the Beast Editor's. */
    public void fill(int tenths) {
        stamina = Math.clamp(tenths, 0, capacity());
        fatigue = 0;
        recovering = stamina == 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Share", share());
        tag.putInt("Fatigue", fatigue);
        tag.putBoolean("Recovering", recovering);
        return tag;
    }
    public void load(CompoundTag tag) {
        stamina = tag.contains("Share", 99) ? (int) Math.round(Math.clamp(tag.getDouble("Share"), 0, 1) * capacity()) : capacity();
        fatigue = Math.clamp(tag.getInt("Fatigue"), 0, CourserTuning.WINDED_TICKS);
        recovering = fatigue > 0 || stamina == 0 || tag.getBoolean("Recovering") && stamina < resume();
    }
}
