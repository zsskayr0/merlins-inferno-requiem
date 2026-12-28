package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Who was born of whom, and what they were called and looked like, the dead as well: a tree is not to lose a branch with them. */
public final class Lineage extends SavedData {
    private static final String KEY = Merlins_inferno.MODID + "_lineage";
    /** So many are written down; past that those that nobody's living mount comes from are left out, the wild and the longest dead first. */
    static final int MOST = 1024;

    /** One of them. {@code name} is empty for one nobody named, {@code owner} null for one of the wild; {@code died} is a day of the world, or -1. */
    public record Entry(UUID id, String name, String coat, boolean female, UUID owner, UUID mother, UUID father, long died) {
        Entry dead(long day) { return new Entry(id, name, coat, female, owner, mother, father, day); }
        boolean of(UUID parent) { return parent.equals(mother) || parent.equals(father); }
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putString("Name", name);
            tag.putString("Coat", coat);
            tag.putBoolean("Female", female);
            if (owner != null) tag.putUUID("Owner", owner);
            if (mother != null) tag.putUUID("Mother", mother);
            if (father != null) tag.putUUID("Father", father);
            tag.putLong("Died", died);
            return tag;
        }
        static Entry load(CompoundTag tag) {
            return new Entry(tag.getUUID("Id"), tag.getString("Name"), tag.getString("Coat"), tag.getBoolean("Female"), known(tag, "Owner"), known(tag, "Mother"), known(tag, "Father"), tag.getLong("Died"));
        }
        private static UUID known(CompoundTag tag, String key) { return tag.hasUUID(key) ? tag.getUUID(key) : null; }
    }
    private final Map<UUID, Entry> all = new LinkedHashMap<>();

    public static Lineage of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Lineage::new, Lineage::load), KEY); }

    public Entry of(UUID one) { return one == null ? null : all.get(one); }
    /** As it is now. */
    public void notes(CreatureMount mob) {
        Life life = mob.company.remembered();
        puts(new Entry(mob.getUUID(), mob.hasCustomName() ? mob.getCustomName().getString() : "", mob.callCoat(), mob.female(), mob.getOwnerUUID(), life.mother, life.father, -1));
    }
    void puts(Entry now) {
        if (now.equals(all.put(now.id, now))) return;
        trims();
        setDirty();
    }
    public void died(UUID one, long day) {
        Entry was = all.get(one);
        if (was == null || was.died >= 0) return;
        all.put(one, was.dead(day));
        setDirty();
    }
    public List<Entry> children(UUID one) { return all.values().stream().filter(other -> other.of(one)).toList(); }
    /** Those that have both parents of it, or one of them. */
    public List<Entry> siblings(Entry one) {
        return all.values().stream().filter(other -> !other.id.equals(one.id) && (one.mother != null && one.mother.equals(other.mother) || one.father != null && one.father.equals(other.father))).toList();
    }
    int size() { return all.size(); }
    private void trims() {
        if (all.size() <= MOST) return;
        Set<UUID> needed = new HashSet<>();
        List<UUID> next = new ArrayList<>();
        for (Entry one : all.values()) if (one.died < 0 && one.owner != null) next.add(one.id);
        while (!next.isEmpty()) {
            UUID id = next.removeLast();
            Entry one = all.get(id);
            if (one == null || !needed.add(id)) continue;
            if (one.mother != null) next.add(one.mother);
            if (one.father != null) next.add(one.father);
        }
        all.values().stream().filter(one -> !needed.contains(one.id)).min(Comparator.comparingLong(Entry::died)).ifPresent(one -> all.remove(one.id));
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        all.values().forEach(one -> list.add(one.save()));
        tag.put("All", list);
        return tag;
    }
    static Lineage load(CompoundTag tag, HolderLookup.Provider registries) {
        Lineage read = new Lineage();
        for (Tag one : tag.getList("All", Tag.TAG_COMPOUND)) if (((CompoundTag) one).hasUUID("Id")) read.all.put(((CompoundTag) one).getUUID("Id"), Entry.load((CompoundTag) one));
        return read;
    }
}
