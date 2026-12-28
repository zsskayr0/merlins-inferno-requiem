package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Every tie between two mounts of the world, and what is remembered of each (see {@link Company}, which is what makes them). */
public final class Ties extends SavedData {
    private static final String KEY = Merlins_inferno.MODID + "_ties";
    /** Blocks between two eggs of one nest at the most, and ticks between their hatching. */
    private static final double NEST = 3;
    private static final long CLUTCH = 72000;

    /** Two of them, whichever is named first. */
    private record Pair(UUID a, UUID b) {
        static Pair of(UUID a, UUID b) { return a.compareTo(b) < 0 ? new Pair(a, b) : new Pair(b, a); }
        UUID other(UUID one) { return one.equals(a) ? b : one.equals(b) ? a : null; }
    }
    private final Map<Pair, Tie> ties = new HashMap<>();
    private final Map<UUID, Life> lives = new HashMap<>();
    /** What players are yet to be told, for having been away: the last of it. */
    private final Map<UUID, java.util.List<Component>> missed = new HashMap<>();
    private static final int MISSED = 12;

    public static Ties of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Ties::new, Ties::load), KEY); }

    /** Null for two that have not met. */
    public Tie between(UUID a, UUID b) { return ties.get(Pair.of(a, b)); }
    Tie put(UUID a, UUID b, Tie tie) {
        ties.put(Pair.of(a, b), tie);
        setDirty();
        return tie;
    }
    public Life life(UUID one) { return lives.computeIfAbsent(one, id -> new Life()); }
    /** All it has to do with. */
    public void each(UUID one, BiConsumer<UUID, Tie> does) {
        for (var entry : java.util.List.copyOf(ties.entrySet())) {
            UUID other = entry.getKey().other(one);
            if (other != null) does.accept(other, entry.getValue());
        }
    }
    void misses(UUID player, Component what) {
        var all = missed.computeIfAbsent(player, id -> new java.util.ArrayList<>());
        all.add(what);
        if (all.size() > MISSED) all.removeFirst();
        setDirty();
    }
    /** All that this one has missed; once. */
    java.util.List<Component> missed(UUID player) {
        var all = missed.remove(player);
        if (all != null) setDirty();
        return all == null ? java.util.List.of() : all;
    }
    void forget(UUID one) {
        ties.keySet().removeIf(pair -> pair.other(one) != null);
        lives.remove(one);
        setDirty();
    }
    /** Out of an egg there. Gives back those that came out of the same nest with it. */
    java.util.List<UUID> hatched(UUID one, GlobalPos egg, long now) {
        var siblings = new java.util.ArrayList<UUID>();
        lives.forEach((id, life) -> {
            if (!id.equals(one) && life.nest != null && life.nest.dimension().equals(egg.dimension()) && Math.abs(now - life.hatched) <= CLUTCH
                    && life.nest.pos().distSqr(egg.pos()) <= NEST * NEST) siblings.add(id);
        });
        Life life = life(one);
        life.nest = egg;
        life.hatched = now;
        for (UUID other : siblings) put(one, other, Tie.kin());
        setDirty();
        return siblings;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        ties.forEach((pair, tie) -> {
            CompoundTag t = tie.save();
            t.putUUID("A", pair.a);
            t.putUUID("B", pair.b);
            all.add(t);
        });
        tag.put("Ties", all);
        ListTag each = new ListTag();
        lives.forEach((id, life) -> {
            CompoundTag t = life.save();
            t.putUUID("Id", id);
            each.add(t);
        });
        tag.put("Lives", each);
        ListTag away = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        missed.forEach((id, told) -> ComponentSerialization.CODEC.listOf().encodeStart(ops, told).ifSuccess(what -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Player", id);
            t.put("Told", what);
            away.add(t);
        }));
        tag.put("Missed", away);
        return tag;
    }
    static Ties load(CompoundTag tag, HolderLookup.Provider registries) {
        Ties all = new Ties();
        for (Tag one : tag.getList("Ties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            if (t.hasUUID("A") && t.hasUUID("B")) all.ties.put(Pair.of(t.getUUID("A"), t.getUUID("B")), Tie.load(t));
        }
        for (Tag one : tag.getList("Lives", Tag.TAG_COMPOUND)) if (((CompoundTag) one).hasUUID("Id")) all.lives.put(((CompoundTag) one).getUUID("Id"), Life.load((CompoundTag) one));
        for (Tag one : tag.getList("Missed", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            if (t.hasUUID("Player")) ComponentSerialization.CODEC.listOf().parse(registries.createSerializationContext(NbtOps.INSTANCE), t.get("Told"))
                    .ifSuccess(told -> all.missed.put(t.getUUID("Player"), new java.util.ArrayList<>(told)));
        }
        return all;
    }
}
