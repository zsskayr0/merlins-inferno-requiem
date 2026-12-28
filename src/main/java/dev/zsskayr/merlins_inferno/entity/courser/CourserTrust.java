package dev.zsskayr.merlins_inferno.entity.courser;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * What a wild Courser thinks of the people that come to it, from 0 to {@value #FULL} each. It is won with food, a little at a time, and
 * lost by blows and by getting on its back too soon. Once there is enough of it, it lets itself be ridden, or throws them off.
 */
public final class CourserTrust {
    public static final int FULL = 100;
    /** From here on it lets them come up to it; and from here they may try to mount it. */
    public static final int NEAR = 25, BACK = 55;
    /** Ticks from one bite to the next that counts. */
    public static final int REST = 160;
    private static final double BITE = 11, HERS = 1.5, THROWN = 12;

    private static final class One { double trust; long fed = Long.MIN_VALUE / 2; }
    private final Map<UUID, One> all = new HashMap<>();

    public double of(UUID who) { return all.containsKey(who) ? all.get(who).trust : 0; }
    /** Whether a bite would count now. */
    public boolean open(UUID who, long now) { return !all.containsKey(who) || now - all.get(who).fed >= REST; }
    /**
     * Food out of a hand. {@code companionship}: of its temperament, 0 to 100; {@code worth}: how good a meal it is, 1 being an apple.
     */
    public double feeds(UUID who, boolean female, double companionship, double worth, long now) {
        One one = all.computeIfAbsent(who, w -> new One());
        one.fed = now;
        return one.trust = Math.min(FULL, one.trust + BITE * (female ? HERS : 1) * (.7 + companionship / 100 * .6) * Math.clamp(worth, .6, 2));
    }
    public void struck(UUID who) { all.computeIfAbsent(who, w -> new One()).trust = 0; }
    public void threw(UUID who) {
        One one = all.computeIfAbsent(who, w -> new One());
        one.trust = Math.max(0, one.trust - THROWN);
    }
    /** How likely it is to keep them on its back; all but sure once it trusts them wholly. */
    public double keeps(UUID who, boolean female) {
        double part = Math.clamp((of(who) - BACK) / (FULL - BACK), 0, 1);
        return of(who) < BACK ? 0 : Math.min(1, (female ? .45 : .25) + .75 * part);
    }
    public void forget() { all.clear(); }

    public ListTag save() {
        ListTag list = new ListTag();
        all.forEach((who, one) -> {
            if (one.trust <= 0) return;
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Who", who);
            tag.putDouble("Trust", one.trust);
            list.add(tag);
        });
        return list;
    }
    public void load(ListTag list) {
        all.clear();
        for (Tag each : list) if (each instanceof CompoundTag tag && tag.hasUUID("Who")) {
            One one = new One();
            one.trust = Math.clamp(tag.getDouble("Trust"), 0, FULL);
            all.put(tag.getUUID("Who"), one);
        }
    }
}
