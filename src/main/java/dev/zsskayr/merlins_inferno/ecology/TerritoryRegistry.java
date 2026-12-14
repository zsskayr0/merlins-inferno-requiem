package dev.zsskayr.merlins_inferno.ecology;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every territory of one dimension, for every species, indexed by 128-block cell, by den anchor and by resident. Lookups
 * cost a handful of cells; nothing here ever walks the whole set on a tick. Server thread only.
 */
public final class TerritoryRegistry extends SavedData {
    private static final String KEY = "merlins_inferno_territories";
    private static final SavedData.Factory<TerritoryRegistry> FACTORY =
            new SavedData.Factory<>(TerritoryRegistry::new, TerritoryRegistry::load, null);
    /** log2 of the cell side in blocks. */
    private static final int CELL_SHIFT = 7;

    private final Map<UUID, Territory> byId = new LinkedHashMap<>();
    private final Map<Long, UUID> byAnchor = new HashMap<>();
    private final Map<UUID, UUID> byResident = new HashMap<>();
    private final Long2ObjectOpenHashMap<List<UUID>> cells = new Long2ObjectOpenHashMap<>();

    public TerritoryRegistry() {}

    public static TerritoryRegistry get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    private static long cell(int x, int z) {
        return ((long) (x >> CELL_SHIFT) << 32) ^ ((z >> CELL_SHIFT) & 0xffffffffL);
    }

    public int size() { return byId.size(); }
    public Iterable<Territory> all() { return byId.values(); }
    public Territory find(UUID id) { return id == null ? null : byId.get(id); }
    public Territory atAnchor(BlockPos anchor) { return find(byAnchor.get(anchor.asLong())); }
    public Territory ofResident(UUID member) { return find(byResident.get(member)); }

    /** Adds the territory, or returns the one already recorded under that id or that den. */
    public Territory register(Territory territory) {
        Territory existing = byId.get(territory.id());
        if (existing == null) existing = atAnchor(territory.anchor());
        if (existing != null) return existing;
        byId.put(territory.id(), territory);
        byAnchor.put(territory.anchor().asLong(), territory.id());
        cells.computeIfAbsent(cell(territory.anchor().getX(), territory.anchor().getZ()), k -> new ArrayList<>()).add(territory.id());
        for (var r : territory.residents()) byResident.put(r.id, territory.id());
        setDirty();
        return territory;
    }

    public void remove(Territory territory) {
        if (byId.remove(territory.id()) == null) return;
        byAnchor.remove(territory.anchor().asLong());
        var list = cells.get(cell(territory.anchor().getX(), territory.anchor().getZ()));
        if (list != null) list.remove(territory.id());
        for (var r : territory.residents()) byResident.remove(r.id, territory.id());
        setDirty();
    }

    /** A creature belongs to at most one territory: joining a new one leaves the old. */
    public boolean join(Territory territory, UUID member, String role, BlockPos pos, long now) {
        Territory previous = ofResident(member);
        if (previous != null && previous != territory) leave(member, now);
        if (!territory.join(member, role, pos, now)) return false;
        byResident.put(member, territory.id());
        setDirty();
        return true;
    }

    public Territory leave(UUID member, long now) {
        UUID id = byResident.remove(member);
        Territory territory = find(id);
        if (territory != null && territory.leave(member, now)) setDirty();
        return territory;
    }

    /** Debug: empties the territory and lifts any abandonment; the members' index entries go with them. */
    public void vacate(Territory territory, long now) {
        for (var r : List.copyOf(territory.residents())) byResident.remove(r.id, territory.id());
        territory.forceVacant(now);
        setDirty();
    }

    /** Territories whose anchor lies within {@code range} blocks (horizontally) of {@code pos}. */
    public List<Territory> near(BlockPos pos, int range, Predicate<Territory> filter) {
        List<Territory> found = new ArrayList<>();
        long r2 = (long) range * range;
        for (int cx = (pos.getX() - range) >> CELL_SHIFT; cx <= (pos.getX() + range) >> CELL_SHIFT; cx++) {
            for (int cz = (pos.getZ() - range) >> CELL_SHIFT; cz <= (pos.getZ() + range) >> CELL_SHIFT; cz++) {
                var list = cells.get(((long) cx << 32) ^ (cz & 0xffffffffL));
                if (list == null) continue;
                for (UUID id : list) {
                    Territory t = byId.get(id);
                    if (t == null || !filter.test(t)) continue;
                    long dx = t.anchor().getX() - pos.getX(), dz = t.anchor().getZ() - pos.getZ();
                    if (dx * dx + dz * dz <= r2) found.add(t);
                }
            }
        }
        return found;
    }

    /** The territory whose ground holds {@code pos}, if any; the closest anchor wins an overlap. */
    public Territory at(BlockPos pos, ResourceLocation species, int margin) {
        Territory best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Territory t : near(pos, 96 + margin, t -> t.species().equals(species) && t.contains(pos, margin))) {
            double d = t.anchor().distSqr(pos);
            if (d < bestDistance) { bestDistance = d; best = t; }
        }
        return best;
    }

    public void changed() { setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Territory t : byId.values()) list.add(t.save());
        tag.put("Territories", list);
        return tag;
    }

    public static TerritoryRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        TerritoryRegistry registry = new TerritoryRegistry();
        ListTag list = tag.getList("Territories", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Territory t = Territory.load(list.getCompound(i));
            if (t == null) continue;
            // A member listed by two records keeps only the first: one creature, one home.
            for (var r : List.copyOf(t.residents())) {
                if (registry.byResident.containsKey(r.id)) t.leave(r.id, t.vacantSince());
            }
            registry.register(t);
        }
        return registry;
    }
}
