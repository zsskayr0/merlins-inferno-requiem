package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/**
 * One of them is gone, and this is how another takes it: all of them are quiet for a while and go to see the place, and what
 * more there is to it is up to its nature. That is made out once it is about to be asked, for it may be far away when it happens.
 */
public final class Mourning {
    public enum Kind { UNTOLD, QUIET, HEAVY, VENGEFUL, ALONE }
    private static final long DAY = Tie.DAY;
    /** Days it lasts for each, how long one it weighs on will not leave, and how much of it kindness can take away in a day. */
    private static final double QUIET = 3, HEAVY = 5, ALONE = 1, STAYS = 1, COMFORT = 1;

    /** Whom it is for, as they were called. */
    public final String name;
    /** Where it happened, and what killed them, or nothing if it was no animal. */
    public final GlobalPos place;
    public final String killer;
    private final long from;
    private Kind kind = Kind.UNTOLD;
    private double shorter, comforted;
    private long day = -1;

    Mourning(String name, GlobalPos place, String killer, long from) {
        this.name = name;
        this.place = place;
        this.killer = killer;
        this.from = from;
    }

    /** What kind it is for one of this nature: where two would do, the one it is furthest into. */
    static Kind of(Temperament nature, boolean known) {
        if (nature == null) return Kind.QUIET;
        double company = nature.now(Scale.COMPANIONSHIP), anger = nature.now(Scale.AGGRESSION), courage = nature.now(Scale.COURAGE);
        double heavy = anger < 50 ? company - 70 : -1, vengeful = known ? Math.max(anger - 65, courage - 75) : -1, alone = 32 - company;
        if (Math.max(alone, Math.max(heavy, vengeful)) < 0 || alone == 0 && heavy < 0 && vengeful < 0) return Kind.QUIET;
        return vengeful >= heavy && vengeful >= alone ? Kind.VENGEFUL : heavy >= alone ? Kind.HEAVY : Kind.ALONE;
    }
    void told(Temperament nature) { if (kind == Kind.UNTOLD) kind = of(nature, !killer.isEmpty()); }

    public Kind kind() { return kind; }
    private double lasts() { return kind == Kind.HEAVY ? HEAVY : kind == Kind.ALONE ? ALONE : QUIET; }
    /** Days since, with what kindness has taken off. */
    private double gone(long now) { return Math.max(0, now - from) / (double) DAY + shorter; }
    boolean over(long now) { return now < from || gone(now) >= lasts(); }
    /** It is not to be moved from where it is. */
    boolean stays(long now) { return kind == Kind.HEAVY && gone(now) < STAYS; }
    boolean avenges(long now) { return kind == Kind.VENGEFUL && !over(now); }
    /** Its owner was good to it; {@code by}, in days. */
    void comfort(double by, long now) {
        if (Math.floorDiv(now, DAY) != day) {
            day = Math.floorDiv(now, DAY);
            comforted = 0;
        }
        by = Math.min(by, COMFORT - comforted);
        if (by <= 0) return;
        comforted += by;
        shorter += by;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, place).result().ifPresent(at -> tag.put("Place", at));
        tag.putString("Killer", killer);
        tag.putLong("From", from);
        tag.putString("Kind", kind.name());
        tag.putDouble("Shorter", shorter);
        tag.putDouble("Comforted", comforted);
        tag.putLong("Day", day);
        return tag;
    }
    static Mourning load(CompoundTag tag) {
        GlobalPos place = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Place")).result().orElse(null);
        if (place == null) return null;
        Mourning one = new Mourning(tag.getString("Name"), place, tag.getString("Killer"), tag.getLong("From"));
        for (Kind k : Kind.values()) if (k.name().equals(tag.getString("Kind"))) one.kind = k;
        one.shorter = tag.getDouble("Shorter");
        one.comforted = tag.getDouble("Comforted");
        one.day = tag.getLong("Day");
        return one;
    }
}
