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

    public static final int RECOVERY = 20;

    public boolean startBite(HydeEffort effort) { return startBite(effort, RECOVERY); }

    /** A bite the Hyde decides on itself may come sooner, by its personality; never sooner than its own animation. */
    public boolean startBite(HydeEffort effort, int recoveryTicks) {
        if (recovery != 0 || rushing || !effort.spend(HydeEffort.BITE)) return false;
        bite = 13;
        recovery = Math.max(14, recoveryTicks);
        return true;
    }

    /** The charge is held, not timed: it ignites from any pace and lasts while the key does, burning breath. */
    public boolean startCharge(HydeEffort effort) { return startCharge(effort, false); }
    /** {@code alight}: it burns already, and has nothing to pay for catching fire. */
    public boolean startCharge(HydeEffort effort, boolean alight) {
        if (rushing) return true;
        if (recovery != 0 || !alight && !effort.spend(effort.chargeCost())) return false;
        rushing = true;
        return true;
    }

    public void stopCharge() {
        if (!rushing) return;
        rushing = false;
        recovery = Math.max(recovery, AFTER_RUSH);
    }

    /** It slows down but burns on: nothing to recover from. */
    public void easeCharge() { rushing = false; }

    public static final double BASE_DAMAGE = 8, MAX_DAMAGE = 18;

    public static double damage(double speed) {
        return Math.clamp(BASE_DAMAGE + 12 * speed, BASE_DAMAGE, MAX_DAMAGE);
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
