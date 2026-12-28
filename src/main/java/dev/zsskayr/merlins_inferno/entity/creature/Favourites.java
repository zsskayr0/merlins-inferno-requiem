package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Which of a player's mounts is their favourite, of whatever kind: nobody chooses it, it is the one they lived most with of
 * late. Kept for the whole world, since the others are seldom loaded with it. Time is the owner's own, as for CreatureBond.
 */
public final class Favourites extends SavedData {
    private static final String KEY = Merlins_inferno.MODID + "_favourites";
    /** Days of play in which half of what was lived is forgotten. */
    static final double HALF = 3;
    /** What there has to be of it for one to be the favourite, and how much more than the last one it takes to replace that. */
    static final double ENOUGH = 4, OUTDOES = 1.25;

    static final class Heart {
        final Map<UUID, Double> lived = new HashMap<>();
        UUID favourite;
        long at;

        /** Gives back whether it became the favourite by this. */
        boolean live(UUID mount, double worth, long now) {
            if (now > at) {
                double left = Math.pow(.5, (now - at) / (HALF * CreatureBond.DAY));
                lived.replaceAll((id, had) -> had * left);
                lived.values().removeIf(had -> had < .01);
            }
            at = now;
            double has = lived.merge(mount, worth, Double::sum);
            if (mount.equals(favourite) || has < ENOUGH || favourite != null && has < lived.getOrDefault(favourite, 0.) * OUTDOES) return false;
            favourite = mount;
            return true;
        }
        void forget(UUID mount) {
            lived.remove(mount);
            if (mount.equals(favourite)) favourite = null;
        }
    }
    private final Map<UUID, Heart> hearts = new HashMap<>();

    public static Favourites of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Favourites::new, Favourites::load), KEY); }

    /** Null while there is none. */
    public UUID of(UUID owner) {
        Heart heart = hearts.get(owner);
        return heart == null ? null : heart.favourite;
    }
    boolean live(UUID owner, UUID mount, double worth, long now) {
        if (worth <= 0) return false;
        setDirty();
        return hearts.computeIfAbsent(owner, id -> new Heart()).live(mount, worth, now);
    }
    /** It died, or is somebody else's now. */
    void forget(UUID mount) {
        for (Heart heart : hearts.values()) heart.forget(mount);
        setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        hearts.forEach((owner, heart) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", owner);
            if (heart.favourite != null) t.putUUID("Favourite", heart.favourite);
            t.putLong("At", heart.at);
            ListTag lived = new ListTag();
            heart.lived.forEach((id, worth) -> {
                CompoundTag one = new CompoundTag();
                one.putUUID("Mount", id);
                one.putDouble("Lived", worth);
                lived.add(one);
            });
            t.put("Mounts", lived);
            all.add(t);
        });
        tag.put("Owners", all);
        return tag;
    }
    static Favourites load(CompoundTag tag, HolderLookup.Provider registries) {
        Favourites all = new Favourites();
        for (Tag one : tag.getList("Owners", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            if (!t.hasUUID("Owner")) continue;
            Heart heart = new Heart();
            if (t.hasUUID("Favourite")) heart.favourite = t.getUUID("Favourite");
            heart.at = t.getLong("At");
            for (Tag l : t.getList("Mounts", Tag.TAG_COMPOUND)) if (((CompoundTag) l).hasUUID("Mount")) heart.lived.put(((CompoundTag) l).getUUID("Mount"), ((CompoundTag) l).getDouble("Lived"));
            all.hearts.put(t.getUUID("Owner"), heart);
        }
        return all;
    }
}
