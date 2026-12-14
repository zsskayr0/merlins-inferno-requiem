package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.nbt.CompoundTag;

/** Recovery includes the active frames and survives save/reload. Hits are never replayed on load. */
public final class HydeAttack {
    private static final int AFTER_RUSH = 20;
    private int bite, recovery;
    private boolean rushing;
    public boolean charging() { return rushing; }
    public boolean biting() { return bite > 0; }
    public boolean active() { return biting() || charging(); }
    public int cooldown() { return recovery; }

    public boolean startBite(HydeEffort effort) {
        if (recovery != 0 || rushing || !effort.spend(HydeEffort.BITE)) return false;
        bite = 13;
        recovery = 20;
        return true;
    }

    /** The charge is held, not timed: it ignites from any pace and lasts while the key does, burning breath. */
    public boolean startCharge(HydeEffort effort) {
        if (rushing) return true;
        if (recovery != 0 || !effort.spend(effort.build().chargeCost)) return false;
        rushing = true;
        return true;
    }

    public void stopCharge() {
        if (!rushing) return;
        rushing = false;
        recovery = Math.max(recovery, AFTER_RUSH);
    }

    private static final double BASE_DAMAGE = 8, MAX_DAMAGE = 18;

    public static double damage(double speed) {
        return Math.clamp(BASE_DAMAGE + 12 * speed, BASE_DAMAGE, MAX_DAMAGE);
    }

    public static float impactProgress(double speed) {
        return (float)((damage(speed) - BASE_DAMAGE) / (MAX_DAMAGE - BASE_DAMAGE));
    }

    public void cancel() { stopCharge(); bite = 0; }
    public boolean advance() {
        if (recovery > 0) recovery--;
        return bite > 0 && --bite == 7;
    }

    public void save(CompoundTag tag) { tag.putInt("HydeRecovery", recovery); }
    public void load(CompoundTag tag) {
        cancel();
        recovery = Math.clamp(tag.getInt("HydeRecovery"), 0, 60);
    }
}
