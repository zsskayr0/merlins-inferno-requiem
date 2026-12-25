package dev.zsskayr.merlins_inferno.entity.krandal;

import net.minecraft.nbt.CompoundTag;

/**
 * The Krandal's breath, in tenths of a stamina point. The Hyde's rules (HydeEffort) with this animal's habits: cruising
 * in lava costs nothing and even lets it recover, running on land empties it fast. Spent, it refuses hard efforts until
 * it has a fifth back; one that trusts its rider goes on past empty and pays in health.
 */
public final class KrandalEffort {
    private KrandalTuning tuning = KrandalTuning.BASE;
    private int stamina = KrandalTuning.STAMINA, fatigue;
    private boolean recovering, pushed;
    private double drainCarry, recoverCarry;
    private float owed;
    /** Health a tick owed for working past empty, and what a single effort costs then. */
    private static final float OVERDRAW = .45F, BURST = 8F;

    public KrandalTuning tuning() { return tuning; }
    public int reserve() { return stamina; }
    public int capacity() { return Math.max(10, tuning.capacity()); }
    public double share() { return stamina / (double) capacity(); }
    public boolean tired() { return recovering; }
    /** Spent, and not willing to be driven past it. */
    public boolean winded() { return recovering && !pushed; }
    public void pushable(boolean pushable) { pushed = pushable; }
    private int resume() { return capacity() / 5; }

    /** A new set of numbers keeps the share of breath it had. */
    public void initialize(KrandalTuning next) {
        int before = capacity();
        tuning = next;
        if (before != capacity()) stamina = Math.clamp(Math.round(stamina * (float) capacity() / before), 0, capacity());
    }

    /** One effort, all at once: an attack, a burst, the roll. Refused when it cannot be paid and nobody insists. */
    public boolean spend(int cost) {
        if (cost <= 0) return true;
        if (!pushed && (recovering || stamina < cost)) return false;
        if (stamina < cost) owed += BURST;
        take(cost);
        return true;
    }
    /** One tick of an effort that is kept up, the held roll: false once there is no breath left for it. */
    public boolean burn(double cost) {
        if (!pushed && (recovering || stamina <= 0)) return false;
        drain(cost);
        return true;
    }
    public boolean affords(int cost) { return pushed || !recovering && stamina >= cost; }

    private void take(double cost) {
        drainCarry += cost;
        int whole = (int) drainCarry;
        drainCarry -= whole;
        stamina = Math.max(0, stamina - whole);
        if (stamina == 0 && !recovering) {
            fatigue = KrandalTuning.WINDED_TICKS;
            recovering = true;
        }
    }

    private void drain(double cost) {
        if (stamina < Math.max(1, cost)) owed += OVERDRAW;
        take(cost);
    }

    /** One tick of moving about. Hard efforts drain; anything gentler gives breath back, most of all lying still. */
    public void tick(boolean land, boolean hard, boolean vertical, double pace, boolean busy) {
        boolean willing = pushed || !recovering;
        if (hard && willing) drain((land ? KrandalTuning.LAND_SPRINT_COST : KrandalTuning.SWIM_FAST_COST) * tuning.locomotion());
        if (vertical && willing) drain(KrandalTuning.VERTICAL_COST * tuning.vertical());
        if (hard || vertical || busy) return;
        recover(pace < .02 ? KrandalTuning.REST_RECOVERY : land || pace < KrandalTuning.SWIM_SLOW * 1.2
                ? KrandalTuning.EASY_RECOVERY : KrandalTuning.CRUISE_RECOVERY, pace < .02 ? 2 : 1);
    }

    private void recover(int amount, int relief) {
        recoverCarry += amount * tuning.recovery();
        int whole = (int) recoverCarry;
        recoverCarry -= whole;
        stamina = Math.min(capacity(), stamina + whole);
        fatigue = Math.max(0, fatigue - relief);
        if (fatigue == 0 && stamina >= resume()) recovering = false;
    }

    /** The health owed since the last call. */
    public float collect() {
        float due = owed;
        owed = 0;
        return due;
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

    /** Load after {@link #initialize}: a reserve saved against another capacity keeps its share. */
    public void load(CompoundTag tag) {
        int saved = tag.contains("Capacity", 99) ? Math.max(1, tag.getInt("Capacity")) : capacity();
        int raw = tag.contains("Reserve", 99) ? tag.getInt("Reserve") : saved;
        stamina = Math.clamp(Math.round(Math.clamp(raw, 0, saved) * (float) capacity() / saved), 0, capacity());
        fatigue = Math.clamp(tag.getInt("Fatigue"), 0, KrandalTuning.WINDED_TICKS);
        recovering = fatigue > 0 || stamina == 0 || tag.getBoolean("Recovering") && stamina < resume();
        drainCarry = recoverCarry = 0;
    }
}
