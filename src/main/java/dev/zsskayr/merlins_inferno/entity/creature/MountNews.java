package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage.Told;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** What each player was told of their mounts that is not to be lost: it can be read again from the sheet they are called from. */
public final class MountNews extends SavedData {
    private static final String KEY = Merlins_inferno.MODID + "_mount_news";
    /** So many of each player's are kept, the newest. */
    static final int MOST = 40;
    private final Map<UUID, List<Told>> all = new HashMap<>();

    public static MountNews of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(MountNews::new, MountNews::load), KEY); }
    public static void tells(MinecraftServer server, UUID player, Component what) { of(server).adds(player, (int) (server.overworld().getDayTime() / 24000) + 1, what); }

    void adds(UUID player, int day, Component what) {
        var news = all.computeIfAbsent(player, id -> new ArrayList<>());
        news.addFirst(new Told(day, what));
        if (news.size() > MOST) news.removeLast();
        setDirty();
    }
    /** The newest first. */
    public List<Told> of(UUID player) { return List.copyOf(all.getOrDefault(player, List.of())); }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        ListTag players = new ListTag();
        all.forEach((id, news) -> {
            CompoundTag t = new CompoundTag();
            ListTag lines = new ListTag();
            for (Told one : news) ComponentSerialization.CODEC.encodeStart(ops, one.sentence()).ifSuccess(what -> {
                CompoundTag line = new CompoundTag();
                line.putInt("Day", one.day());
                line.put("What", what);
                lines.add(line);
            });
            t.putUUID("Player", id);
            t.put("News", lines);
            players.add(t);
        });
        tag.put("Players", players);
        return tag;
    }
    static MountNews load(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        MountNews read = new MountNews();
        for (Tag one : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            List<Told> news = new ArrayList<>();
            for (Tag line : t.getList("News", Tag.TAG_COMPOUND))
                ComponentSerialization.CODEC.parse(ops, ((CompoundTag) line).get("What")).ifSuccess(what -> news.add(new Told(((CompoundTag) line).getInt("Day"), what)));
            read.all.put(t.getUUID("Player"), news);
        }
        return read;
    }
}
