package dev.zsskayr.merlins_inferno.entity.wyvern;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The wild ones that have left the nest they grew up in and have no other yet. Out of everybody's sight they are only kept here, until one of them comes by a nest. */
final class Wanderers extends SavedData {
    private static final String KEY = "merlins_inferno_wanderers";
    /** So many of a kind; the one that has been about for longest is forgotten first. */
    private static final int MOST = 6;
    private final List<CompoundTag> all = new ArrayList<>();

    static Wanderers of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Wanderers::new, Wanderers::load, null), KEY); }

    void keeps(WyvernEntity mob) {
        CompoundTag tag = new CompoundTag();
        if (!mob.saveAsPassenger(tag)) return;
        keeps(mob.kind().id(), mob.female(), tag);
    }
    void keeps(String kind, boolean female, CompoundTag tag) {
        tag.putString("Kind", kind);
        tag.putBoolean("Female", female);
        all.add(tag);
        if (all.stream().filter(one -> one.getString("Kind").equals(kind)).count() > MOST) all.remove(all.stream().filter(one -> one.getString("Kind").equals(kind)).findFirst().orElseThrow());
        setDirty();
    }
    /** One of that kind and sex, which is here no more; null when there is none. */
    CompoundTag takes(String kind, boolean female, Predicate<CompoundTag> fits) {
        for (CompoundTag one : all) if (one.getString("Kind").equals(kind) && one.getBoolean("Female") == female && fits.test(one)) {
            all.remove(one);
            setDirty();
            return one;
        }
        return null;
    }
    int size() { return all.size(); }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        list.addAll(all);
        tag.put("All", list);
        return tag;
    }
    static Wanderers load(CompoundTag tag, HolderLookup.Provider registries) {
        Wanderers read = new Wanderers();
        for (Tag one : tag.getList("All", Tag.TAG_COMPOUND)) read.all.add((CompoundTag) one);
        return read;
    }
}
