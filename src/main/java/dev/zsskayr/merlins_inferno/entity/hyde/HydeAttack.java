package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.nbt.CompoundTag;

/** Recovery includes the active frames and survives save/reload. Hits are never replayed on load. */
public final class HydeAttack {
    public static final int CHARGE_TICKS = 12;
    private int bite, charge, recovery;
    public boolean charging() { return charge > 0; }
    public boolean biting() { return bite > 0; }
    public boolean active() { return biting() || charging(); }
    public int cooldown() { return recovery; }

    public boolean startBite(HydeEffort effort) {
        if (recovery != 0 || !effort.spend(HydeEffort.BITE)) return false;
        bite = 13;
        recovery = 24;
        return true;
    }

    public boolean startCharge(HydeEffort effort, double speed, double forwardSpeed) {
        if (recovery != 0 || !(speed >= .43 && forwardSpeed >= .9 * speed)
                || !effort.spend(effort.build().chargeCost)) return false;
        charge = CHARGE_TICKS;
        recovery = 60;
        return true;
    }

    public static double damage(double speed) {
        return Math.clamp(8 + 12 * speed, 8, 18);
    }

    public void cancel() { charge = bite = 0; }
    public boolean advance() {
        if (recovery > 0) recovery--;
        if (charge > 0) charge--;
        return bite > 0 && --bite == 7;
    }

    public void save(CompoundTag tag) { tag.putInt("HydeRecovery", recovery); }
    public void load(CompoundTag tag) {
        cancel();
        recovery = Math.clamp(tag.getInt("HydeRecovery"), 0, 60);
    }
}
