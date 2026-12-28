package dev.zsskayr.merlins_inferno.entity.creature.ties;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/** What the world remembers of one mount among the others: its last days in a few lines, whom it mourns, and when its owner last had time for it. */
public final class Life {
    /** What there is to tell. Each is a sentence with both their names in it, and only ever of what did happen. */
    public enum Event {
        MET, FRIENDS, SIBLINGS, STRAINED_HOUSE, STRAINED_FOOD, STRAINED_JEALOUSY, RIVALS, FEUDING, FOUGHT, RECONCILED, TOOK_FOOD, SIDE_BY_SIDE,
        FAVOURITE, LEFT_OUT, MOURNS, AVENGED, PLAYED, SLEPT, CONSOLED, ASKED,
        COUPLE, EXPECTING, LAID, BORE, BORN,
        SHELTERED, NESTED, LENT_TAIL, CAUGHT_TAIL, WASHED, BATHED, TAUGHT, LEARNED,
        TAUGHT_HOWL, LEARNED_HOWL, TAUGHT_NOTE, LEARNED_NOTE,
        SWAM, ESCORTED, SWAM_ALONG, CARRIED, RODE, TAUGHT_LEAP, LEARNED_LEAP,
        /** The other is a player here, not a mount: whoever fed it as it lay fallen, in its owner's place. */
        SAVED;
        public String key() { return "message.merlins_inferno.ties." + name().toLowerCase(Locale.ROOT); }
        /** What its owner is not to miss: it is kept among the news of their mounts (MountNews), and told in a letter to one who was away. */
        public boolean kept() { return this == FRIENDS || this == RIVALS || this == FEUDING || this == MOURNS || this == COUPLE || this == LAID || this == BORE || this == SAVED; }
    }
    /** One line of it: {@code other} may be null, and {@code name} is what they were called then; {@code day} is one of the world's. */
    public record Line(Event event, UUID other, String name, long day) {}
    /** Lines that are kept: of what went on of late, and of whom it has met, which the others do not push out. */
    static final int MOST = 8, MET = 24;
    /** Days without its owner's time until it feels left out, if another had it. */
    static final double PATIENCE = 3;

    /** When its owner last did anything with it, in their own ticks; -1 before the first. */
    long tended = -1;
    /** It feels left out, what that has cost its bond so far, and how far that may go down by it. */
    boolean left;
    double cost, floor, owed;
    /** Where the egg it came out of lay, and when that was, in the world's ticks. */
    GlobalPos nest;
    long hatched;
    Mourning mourning;
    /** When it was last about, in the world's ticks; and, if its land lay still for a while before, until when and since when it is about again. */
    private long seen = -1, before = -1, woke = -1;
    /** Ticks after which it was not about. */
    static final int STILL = 2400;
    /** Of whom it was born, where that is known. */
    UUID mother, father;
    /** Who looked at it through a lens: they know what is in its blood for good, and nobody else does by that. */
    final Set<UUID> readers = new HashSet<>();
    /** Those she carries, when they are due in the world's ticks, or -1 for a kind that counts it itself, and until when she rests after the last. */
    List<Unborn> litter = List.of();
    long due = -1, rests;
    private final List<Line> lines = new ArrayList<>();

    /** The newest first. */
    public List<Line> lines() { return List.copyOf(lines); }
    public boolean left() { return left; }
    /** Of whom it was born; what is known of that already stays. */
    public void descends(UUID mother, UUID father) {
        if (this.mother == null) this.mother = mother;
        if (this.father == null) this.father = father;
    }
    /** Whether the two are too close to have young of each other: a parent and its own, or two of the same parents. */
    public boolean kin(Life other, UUID own, UUID theirs) {
        return theirs.equals(mother) || theirs.equals(father) || own.equals(other.mother) || own.equals(other.father)
                || mother != null && mother.equals(other.mother) || father != null && father.equals(other.father);
    }

    /** False when that has been told of the two today already. */
    boolean tell(Event event, UUID other, String name, long day) {
        for (Line line : lines) if (line.event == event && line.day == day && java.util.Objects.equals(line.other, other)) return false;
        lines.addFirst(new Line(event, other, name, day));
        trims();
        return true;
    }
    private void trims() {
        int met = 0, lately = 0;
        for (var each = lines.iterator(); each.hasNext(); ) if (each.next().event == Event.MET ? ++met > MET : ++lately > MOST) each.remove();
    }
    /** It is about. */
    void looks(long now) {
        if (now - seen > STILL) {
            before = seen;
            woke = now;
        }
        seen = now;
    }
    /** Whether it has been nowhere since then, its land having lain still. */
    boolean stayed(long since, long now) {
        return Math.abs(seen - since) <= STILL || Math.abs(before - since) <= STILL && now - woke <= STILL;
    }
    /** Its owner had time for it. */
    void tend(long now) {
        tended = now;
        if (left) owed = cost;
        left = false;
    }
    /** Another has had its owner's time of late, and it has not. {@code company}: how much it cares for any. */
    static boolean aside(long tended, long others, double company, long now) {
        return company >= 32 && tended >= 0 && others >= 0 && now - tended >= PATIENCE * Tie.DAY && now - others <= Tie.DAY;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Tended", tended);
        tag.putBoolean("Left", left);
        tag.putDouble("Cost", cost);
        tag.putDouble("Floor", floor);
        tag.putDouble("Owed", owed);
        if (nest != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, nest).result().ifPresent(at -> tag.put("Nest", at));
        tag.putLong("Hatched", hatched);
        if (mourning != null) tag.put("Mourning", mourning.save());
        tag.putLongArray("About", new long[]{seen, before, woke});
        if (mother != null) tag.putUUID("Mother", mother);
        if (father != null) tag.putUUID("Father", father);
        if (!readers.isEmpty()) {
            ListTag all = new ListTag();
            for (UUID one : readers) all.add(NbtUtils.createUUID(one));
            tag.put("Readers", all);
        }
        if (due >= 0) tag.putLong("Due", due);
        if (!litter.isEmpty()) {
            Unborn.CODEC.listOf().encodeStart(NbtOps.INSTANCE, litter).result().ifPresent(all -> tag.put("Litter", all));
        }
        tag.putLong("Rests", rests);
        ListTag list = new ListTag();
        for (Line line : lines) {
            CompoundTag t = new CompoundTag();
            t.putString("Event", line.event.name());
            if (line.other != null) t.putUUID("Other", line.other);
            t.putString("Name", line.name);
            t.putLong("Day", line.day);
            list.add(t);
        }
        tag.put("Lines", list);
        return tag;
    }
    static Life load(CompoundTag tag) {
        Life life = new Life();
        life.tended = tag.getLong("Tended");
        life.left = tag.getBoolean("Left");
        life.cost = tag.getDouble("Cost");
        life.floor = tag.getDouble("Floor");
        life.owed = tag.getDouble("Owed");
        if (tag.contains("Nest")) life.nest = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Nest")).result().orElse(null);
        life.hatched = tag.getLong("Hatched");
        if (tag.contains("Mourning")) life.mourning = Mourning.load(tag.getCompound("Mourning"));
        long[] about = tag.getLongArray("About");
        if (about.length == 3) {
            life.seen = about[0];
            life.before = about[1];
            life.woke = about[2];
        }
        if (tag.hasUUID("Mother")) life.mother = tag.getUUID("Mother");
        if (tag.hasUUID("Father")) life.father = tag.getUUID("Father");
        for (Tag one : tag.getList("Readers", Tag.TAG_INT_ARRAY)) life.readers.add(NbtUtils.loadUUID(one));
        life.due = tag.contains("Due") ? tag.getLong("Due") : -1;
        if (tag.contains("Litter")) life.litter = Unborn.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Litter")).result().orElse(List.of());
        life.rests = tag.getLong("Rests");
        for (Tag one : tag.getList("Lines", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            for (Event e : Event.values()) if (e.name().equals(t.getString("Event")))
                life.lines.add(new Line(e, t.hasUUID("Other") ? t.getUUID("Other") : null, t.getString("Name"), t.getLong("Day")));
        }
        life.trims();
        return life;
    }
}
